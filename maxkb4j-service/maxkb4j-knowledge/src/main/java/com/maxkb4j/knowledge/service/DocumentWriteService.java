package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.knowledge.dto.DocStrategy;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.Index;
import com.maxkb4j.knowledge.entity.*;
import com.maxkb4j.knowledge.event.DocumentIndexEvent;
import com.maxkb4j.knowledge.mapper.DocumentMapper;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author tarzan
 * @date 2024-12-25 17:00:26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentWriteService extends ServiceImpl<DocumentMapper, DocumentEntity> implements IDocumentApi {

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
        doBatchCreateDocs(knowledgeId, knowledgeType, "document", docs);
        return true;
    }

    /**
     * 支持指定资源类型（如 image）并返回创建出的文档 ID。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<String> batchCreateImageDocs(String knowledgeId, int knowledgeType, String resourceType,
                                             List<DocumentSimple> docs) {
        return doBatchCreateDocs(knowledgeId, knowledgeType, resourceType, docs);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<String> doBatchCreateDocs(String knowledgeId, int knowledgeType, String resourceType,
                                           List<DocumentSimple> docs) {
        if (CollectionUtils.isEmpty(docs)) {
            return List.of();
        }
        String userId = userContext.isLogin() ? userContext.getUserId() : null;
        if (userId == null) {
            // 异步抓取等无登录上下文场景，回退到知识库创建人
            KnowledgeEntity knowledge = knowledgeMapper.selectById(knowledgeId);
            userId = knowledge == null ? null : knowledge.getUserId();
        }
        List<ProblemEntity> knowledgeProblems = problemService.lambdaQuery()
                .eq(ProblemEntity::getKnowledgeId, knowledgeId)
                .list();
        List<DocumentEntity> documentEntities = new ArrayList<>();
        List<ParagraphEntity> paragraphEntities = new ArrayList<>();
        List<ProblemParagraphEntity> problemParagraphs = new ArrayList<>();
        List<ProblemEntity> problemEntities = new ArrayList<>();

        for (DocumentSimple d : docs) {
            DocStrategy docStrategy=d.getDocStrategy();
            Index indexStrategy=docStrategy.getIndex();
            if (indexStrategy!=null&&Boolean.TRUE.equals(indexStrategy.getTitleAsQuestion())) {
                d.getParagraphs().forEach(e->{
                    if (StringUtils.isNotBlank(e.getTitle())){
                        e.setProblemList(List.of(e.getTitle()));
                    }
                });
            }
            DocumentEntity doc = new DocumentEntity(knowledgeId, d.getName(), knowledgeType, resourceType);
            doc.setUserId(userId);
            AtomicInteger docCharLength = new AtomicInteger();
            if (!CollectionUtils.isEmpty(d.getParagraphs())) {
                int index = 1;
                for (var p : d.getParagraphs()) {
                    String content = p.getContent() != null ? p.getContent() : "";
                    ParagraphEntity paragraph = paragraphService.createParagraph(knowledgeId, doc.getId(), p.getTitle(), content, index);
                    paragraphEntities.add(paragraph);
                    docCharLength.addAndGet(content.length());
                    if (!CollectionUtils.isEmpty(p.getProblemList())) {
                        for (String problem : p.getProblemList()) {
                            if (problem == null) continue;
                            problem = problem.trim();
                            if (problem.isEmpty()) continue;
                            String problemId = IdWorker.get32UUID();
                            ProblemEntity existingProblem = problemService.findProblem(problem, knowledgeProblems);
                            if (existingProblem == null) {
                                ProblemEntity problemEntity = ProblemEntity.createDefault();
                                problemEntity.setId(problemId);
                                problemEntity.setKnowledgeId(knowledgeId);
                                problemEntity.setContent(problem);
                                problemEntities.add(problemEntity);
                                knowledgeProblems.add(problemEntity);
                            } else {
                                problemId = existingProblem.getId();
                            }
                            if (isExistProblemParagraph(paragraph.getId(), problemId, problemParagraphs)) {
                                ProblemParagraphEntity pp = new ProblemParagraphEntity();
                                pp.setKnowledgeId(knowledgeId);
                                pp.setParagraphId(paragraph.getId());
                                pp.setDocumentId(doc.getId());
                                pp.setProblemId(problemId);
                                problemParagraphs.add(pp);
                            }
                        }
                    }
                    index++;
                }
            }
            doc.setCharLength(docCharLength.get());
            String sourceFileId = Optional.ofNullable(d.getSourceFileId()).orElse("");
            JSONObject meta = Optional.ofNullable(d.getMeta()).orElseGet(JSONObject::new);
            meta.put("allowDownload", true);
            meta.put("sourceFileId", sourceFileId);
            doc.setMeta(meta);
            documentEntities.add(doc);
        }
        this.saveBatch(documentEntities);
        if (!paragraphEntities.isEmpty()) {
            paragraphService.saveBatch(paragraphEntities);
        }
        List<String> docIds = documentEntities.stream().map(DocumentEntity::getId).toList();
        if (!problemEntities.isEmpty()) {
            problemService.saveBatch(problemEntities);
        }
        if (!problemParagraphs.isEmpty()) {
            problemParagraphService.saveBatch(problemParagraphs);
        }
        publishDocumentIndexEvent(knowledgeId, docIds, List.of("0"));
        return docIds;
    }

    private boolean isExistProblemParagraph(String paragraphId, String problemId, List<ProblemParagraphEntity> problemParagraphs) {
        return problemParagraphs.stream().noneMatch(e -> problemId.equals(e.getProblemId()) && paragraphId.equals(e.getParagraphId()));
    }

    // ===== 封装事件发布 =====
    private void publishDocumentIndexEvent(String knowledgeId, List<String> docIds, List<String> stateList) {
        if (!docIds.isEmpty()) {
            eventPublisher.publishEvent(new DocumentIndexEvent(this, knowledgeId, docIds, stateList));
        }
    }
}