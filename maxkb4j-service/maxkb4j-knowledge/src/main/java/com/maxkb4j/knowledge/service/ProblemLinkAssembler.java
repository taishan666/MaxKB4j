package com.maxkb4j.knowledge.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.knowledge.entity.ProblemEntity;
import com.maxkb4j.knowledge.entity.ProblemParagraphEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 文档批量创建时的问题装配器：按内容复用知识库既有问题，为新问题生成实体，
 * 并生成去重后的问题-段落关联。仅做内存装配，不触碰持久化。
 */
class ProblemLinkAssembler {

    private final String knowledgeId;
    private final Map<String, ProblemEntity> problemsByContent = new LinkedHashMap<>();
    private final List<ProblemEntity> newProblems = new ArrayList<>();
    private final List<ProblemParagraphEntity> links = new ArrayList<>();
    private final Set<LinkKey> linkedKeys = new HashSet<>();

    ProblemLinkAssembler(String knowledgeId, List<ProblemEntity> existingProblems) {
        this.knowledgeId = knowledgeId;
        if (existingProblems != null) {
            existingProblems.forEach(problem -> problemsByContent.putIfAbsent(problem.getContent(), problem));
        }
    }

    /**
     * 为段落建立问题关联：空白问题被忽略，重复的段落-问题组合只生成一条关联。
     */
    void link(String documentId, String paragraphId, List<String> problems) {
        if (problems == null) {
            return;
        }
        for (String problem : problems) {
            if (problem == null) {
                continue;
            }
            String content = problem.trim();
            if (content.isEmpty()) {
                continue;
            }
            String problemId = resolveProblemId(content);
            if (linkedKeys.add(new LinkKey(paragraphId, problemId))) {
                ProblemParagraphEntity link = new ProblemParagraphEntity();
                link.setKnowledgeId(knowledgeId);
                link.setDocumentId(documentId);
                link.setParagraphId(paragraphId);
                link.setProblemId(problemId);
                links.add(link);
            }
        }
    }

    List<ProblemEntity> newProblems() {
        return newProblems;
    }

    List<ProblemParagraphEntity> links() {
        return links;
    }

    private String resolveProblemId(String content) {
        ProblemEntity problem = problemsByContent.get(content);
        if (problem == null) {
            problem = ProblemEntity.createDefault();
            problem.setId(IdWorker.get32UUID());
            problem.setKnowledgeId(knowledgeId);
            problem.setContent(content);
            problemsByContent.put(content, problem);
            newProblems.add(problem);
        }
        return problem.getId();
    }

    private record LinkKey(String paragraphId, String problemId) {
    }
}
