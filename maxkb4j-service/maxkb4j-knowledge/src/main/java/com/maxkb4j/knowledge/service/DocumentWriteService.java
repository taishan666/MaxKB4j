package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.knowledge.dto.DocStrategy;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.Index;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.entity.DocumentEntity;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.entity.ParagraphEntity;
import com.maxkb4j.knowledge.entity.ProblemEntity;
import com.maxkb4j.knowledge.event.DocumentIndexEvent;
import com.maxkb4j.knowledge.mapper.DocumentMapper;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 17:00:26
 */
@Service
@RequiredArgsConstructor
public class DocumentWriteService extends ServiceImpl<DocumentMapper, DocumentEntity> implements IDocumentApi {

    private static final String RESOURCE_TYPE_DOCUMENT = "document";
    private static final String INITIAL_INDEX_STATE = "0";

    private final IParagraphService paragraphService;
    private final IProblemService problemService;
    private final IProblemParagraphService problemParagraphService;
    private final ApplicationEventPublisher eventPublisher;
    private final UserContext userContext;
    private final KnowledgeMapper knowledgeMapper;

    @Override
    public boolean existsByKnowledgeIdAndId(String knowledgeId, String docId) {
        return this.count(Wrappers.<DocumentEntity>lambdaQuery()
                .eq(DocumentEntity::getKnowledgeId, knowledgeId)
                .eq(DocumentEntity::getId, docId)) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean batchCreateDocs(String knowledgeId, int knowledgeType, List<DocumentSimple> docs) {
        createDocuments(knowledgeId, knowledgeType, RESOURCE_TYPE_DOCUMENT, docs);
        return true;
    }

    /**
     * 支持指定资源类型（如 image）并返回创建出的文档 ID。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<String> batchCreateImageDocs(String knowledgeId, int knowledgeType, String resourceType,
                                             List<DocumentSimple> docs) {
        return createDocuments(knowledgeId, knowledgeType, resourceType, docs);
    }

    private List<String> createDocuments(String knowledgeId, int knowledgeType, String resourceType,
                                         List<DocumentSimple> docs) {
        if (CollectionUtils.isEmpty(docs)) {
            return List.of();
        }
        String userId = resolveOwnerId(knowledgeId);
        ProblemLinkAssembler problemAssembler = new ProblemLinkAssembler(knowledgeId, listKnowledgeProblems(knowledgeId));
        List<DocumentEntity> documents = new ArrayList<>();
        List<ParagraphEntity> paragraphs = new ArrayList<>();
        for (DocumentSimple source : docs) {
            DocumentEntity document = buildDocument(knowledgeId, knowledgeType, resourceType, userId, source);
            document.setCharLength(charLength(source));
            documents.add(document);
            paragraphs.addAll(buildParagraphs(knowledgeId, document, source, problemAssembler));
        }
        this.saveBatch(documents);
        if (!paragraphs.isEmpty()) {
            paragraphService.saveBatch(paragraphs);
        }
        if (!problemAssembler.newProblems().isEmpty()) {
            problemService.saveBatch(problemAssembler.newProblems());
        }
        if (!problemAssembler.links().isEmpty()) {
            problemParagraphService.saveBatch(problemAssembler.links());
        }
        List<String> docIds = documents.stream().map(DocumentEntity::getId).toList();
        eventPublisher.publishEvent(new DocumentIndexEvent(this, knowledgeId, docIds, List.of(INITIAL_INDEX_STATE)));
        return docIds;
    }

    private String resolveOwnerId(String knowledgeId) {
        String userId = userContext.isLogin() ? userContext.getUserId() : null;
        if (userId != null) {
            return userId;
        }
        // 异步抓取等无登录上下文场景，回退到知识库创建人
        KnowledgeEntity knowledge = knowledgeMapper.selectById(knowledgeId);
        return knowledge == null ? null : knowledge.getUserId();
    }

    private List<ProblemEntity> listKnowledgeProblems(String knowledgeId) {
        return problemService.lambdaQuery()
                .eq(ProblemEntity::getKnowledgeId, knowledgeId)
                .list();
    }

    private static DocumentEntity buildDocument(String knowledgeId, int knowledgeType, String resourceType,
                                                String userId, DocumentSimple source) {
        DocumentEntity document = new DocumentEntity(knowledgeId, source.getName(), knowledgeType, resourceType);
        document.setUserId(userId);
        JSONObject meta = document.getMeta();
        if (source.getMeta() != null) {
            meta.putAll(source.getMeta());
        }
        meta.put("allowDownload", true);
        meta.put("sourceFileId", source.getSourceFileId() == null ? "" : source.getSourceFileId());
        return document;
    }

    private List<ParagraphEntity> buildParagraphs(String knowledgeId, DocumentEntity document, DocumentSimple source,
                                                  ProblemLinkAssembler problemAssembler) {
        List<ParagraphEntity> paragraphs = new ArrayList<>();
        if (CollectionUtils.isEmpty(source.getParagraphs())) {
            return paragraphs;
        }
        int position = 1;
        for (ParagraphSimple paragraphSource : source.getParagraphs()) {
            ParagraphEntity paragraph = paragraphService.createParagraph(knowledgeId, document.getId(),
                    paragraphSource.getTitle(), contentOf(paragraphSource), position++);
            paragraphs.add(paragraph);
            problemAssembler.link(document.getId(), paragraph.getId(),
                    resolveProblems(paragraphSource, source.getDocStrategy()));
        }
        return paragraphs;
    }

    private static List<String> resolveProblems(ParagraphSimple paragraph, DocStrategy strategy) {
        Index index = strategy == null ? null : strategy.getIndex();
        if (index != null && Boolean.TRUE.equals(index.getTitleAsQuestion())
                && StringUtils.isNotBlank(paragraph.getTitle())) {
            return List.of(paragraph.getTitle());
        }
        return paragraph.getProblemList();
    }

    private static int charLength(DocumentSimple source) {
        if (CollectionUtils.isEmpty(source.getParagraphs())) {
            return 0;
        }
        return source.getParagraphs().stream().mapToInt(paragraph -> contentOf(paragraph).length()).sum();
    }

    private static String contentOf(ParagraphSimple paragraph) {
        return paragraph.getContent() == null ? "" : paragraph.getContent();
    }
}
