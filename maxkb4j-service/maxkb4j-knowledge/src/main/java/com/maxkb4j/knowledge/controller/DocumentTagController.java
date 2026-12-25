package com.maxkb4j.knowledge.controller;

import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.DocumentTagAddDTO;
import com.maxkb4j.knowledge.entity.DocumentEntity;
import com.maxkb4j.knowledge.entity.DocumentTagEntity;
import com.maxkb4j.knowledge.entity.TagEntity;
import com.maxkb4j.knowledge.service.IDocumentService;
import com.maxkb4j.knowledge.service.IDocumentTagService;
import com.maxkb4j.knowledge.service.IKnowledgeService;
import com.maxkb4j.knowledge.service.ITagService;
import com.maxkb4j.knowledge.service.TemplateService;
import com.maxkb4j.knowledge.vo.TagListVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @author tarzan
 * @date 2024-12-25 16:00:15
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class DocumentTagController {

    private final IDocumentTagService documentTagService;
    private final IDocumentService documentService;
    private final ITagService tagService;
    private final IKnowledgeService knowledgeService;
    private final TemplateService templateService;

    @SaCheckPerm(PermissionEnum.KNOWLEDGE_TAG_CREATE)
    @GetMapping("/knowledge/{id}/tags/template/export")
    public void tagTemplateExport(@PathVariable("id") String id, HttpServletResponse response) throws Exception {
        if (knowledgeService.getById(id) == null) {
            throw new ApiException("knowledge.not.exists");
        }
        templateService.tagTemplateExport(response);
    }

    @SaCheckPerm(PermissionEnum.KNOWLEDGE_TAG_CREATE)
    @PostMapping("/knowledge/{id}/tags/import")
    public R<Void> importTags(@PathVariable("id") String id, @RequestParam("file") MultipartFile file) {
        if (knowledgeService.getById(id) == null) {
            throw new ApiException("knowledge.not.exists");
        }
        tagService.importTags(id, file);
        return R.success();
    }

    @SaCheckPerm(PermissionEnum.KNOWLEDGE_DOCUMENT_READ)
    @GetMapping("/knowledge/{id}/document/{docId}/tags")
    public R<List<TagListVO>> listTags(@PathVariable("id") String id, @PathVariable String docId, @RequestParam(required = false) String name) {
        if (documentExists(id, docId)) {
            return R.data(List.of());
        }
        return R.data(documentTagService.listTags(docId, name));
    }

    @SaCheckPerm(PermissionEnum.KNOWLEDGE_DOCUMENT_EDIT)
    @PostMapping("/knowledge/{id}/document/{docId}/tags")
    public R<Boolean> addTags(@PathVariable("id") String id, @PathVariable String docId, @RequestBody List<String> tagIds) {
        if (documentExists(id, docId) || tagsBelongToKnowledge(id, tagIds)) {
            return R.status(false);
        }
        List<DocumentTagEntity> documentTags = new ArrayList<>();
        if (tagIds.isEmpty()) {
            return R.status(true);
        }
        Set<String> existTagIds = documentTagService.lambdaQuery()
                .select(DocumentTagEntity::getTagId)
                .eq(DocumentTagEntity::getDocumentId, docId)
                .in(DocumentTagEntity::getTagId, tagIds)
                .list()
                .stream()
                .map(DocumentTagEntity::getTagId)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> addTagIds = new HashSet<>();
        for (String tagId : tagIds) {
            if (!existTagIds.contains(tagId) && addTagIds.add(tagId)) {
                DocumentTagEntity documentTag = new DocumentTagEntity();
                documentTag.setDocumentId(docId);
                documentTag.setTagId(tagId);
                documentTags.add(documentTag);
            }
        }
        return R.status(documentTags.isEmpty() || documentTagService.saveBatch(documentTags));
    }


    @SaCheckPerm(PermissionEnum.KNOWLEDGE_DOCUMENT_TAG)
    @PostMapping("/knowledge/{id}/document/batch_add_tag")
    public R<Boolean> batchAddTags(@PathVariable("id") String id, @Valid @RequestBody DocumentTagAddDTO dto) {
        List<DocumentTagEntity> documentTags = new ArrayList<>();
        List<String> documentIds = dto.getDocumentIds();
        List<String> tagIds = dto.getTagIds();
        if (documentIds.isEmpty() || tagIds.isEmpty()) {
            return R.status(true);
        }
        if (!documentsBelongToKnowledge(id, documentIds) || tagsBelongToKnowledge(id, tagIds)) {
            return R.status(false);
        }
        Set<String> existDocumentTags = documentTagService.lambdaQuery()
                .select(DocumentTagEntity::getDocumentId, DocumentTagEntity::getTagId)
                .in(DocumentTagEntity::getDocumentId, documentIds)
                .in(DocumentTagEntity::getTagId, tagIds)
                .list()
                .stream()
                .map(documentTag -> documentTag.getDocumentId() + ":" + documentTag.getTagId())
                .collect(java.util.stream.Collectors.toSet());
        Set<String> addDocumentTags = new HashSet<>();
        for (String documentId : documentIds) {
            for (String tagId : tagIds) {
                String key = documentId + ":" + tagId;
                if (!existDocumentTags.contains(key) && addDocumentTags.add(key)) {
                    DocumentTagEntity documentTag = new DocumentTagEntity();
                    documentTag.setDocumentId(documentId);
                    documentTag.setTagId(tagId);
                    documentTags.add(documentTag);
                }
            }
        }
        return R.status(documentTags.isEmpty() || documentTagService.saveBatch(documentTags));
    }


    @SaCheckPerm(PermissionEnum.KNOWLEDGE_DOCUMENT_TAG)
    @PutMapping("/knowledge/{id}/document/{docId}/tags/batch_delete")
    public R<Boolean> batchDeleteTags(@PathVariable("id") String id, @PathVariable String docId, @RequestBody List<String> tagIds) {
        if (documentExists(id, docId) || tagIds == null) {
            return R.status(false);
        }
        if (tagIds.isEmpty()) {
            return R.status(true);
        }
        return R.status(documentTagService.lambdaUpdate()
                .eq(DocumentTagEntity::getDocumentId, docId)
                .in(DocumentTagEntity::getTagId, tagIds)
                .remove());
    }

    private boolean documentExists(String knowledgeId, String docId) {
        return documentService.lambdaQuery().eq(DocumentEntity::getKnowledgeId,knowledgeId).eq(DocumentEntity::getId,docId).exists();
    }

    private boolean documentsBelongToKnowledge(String knowledgeId, List<String> documentIds) {
        long count = documentService.lambdaQuery()
                .eq(DocumentEntity::getKnowledgeId, knowledgeId)
                .in(DocumentEntity::getId, documentIds)
                .count();
        return count == documentIds.stream().distinct().count();
    }

    private boolean tagsBelongToKnowledge(String knowledgeId, List<String> tagIds) {
        if (tagIds == null) {
            return true;
        }
        if (tagIds.isEmpty()) {
            return false;
        }
        long count = tagService.lambdaQuery()
                .eq(TagEntity::getKnowledgeId, knowledgeId)
                .in(TagEntity::getId, tagIds)
                .count();
        return count != tagIds.stream().distinct().count();
    }
}
