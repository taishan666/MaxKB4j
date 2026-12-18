package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.KnowledgeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.core.support.RagContentInjector;
import com.maxkb4j.knowledge.service.IRetrieveService;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.ValueType;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;

/**
 * 知识库搜索节点：按问题检索段落，并给出会被直接返回的命中内容。
 */
public class SearchKnowledgeNode extends WorkflowNode {

    /** 引用上限缺省值，与前端应用默认配置保持一致。 */
    private static final int DEFAULT_MAX_PARAGRAPH_CHAR_NUMBER = 5000;

    private static final RagContentInjector CONTENT_INJECTOR = new RagContentInjector();

    private final IRetrieveService retrieveService;

    public SearchKnowledgeNode(LfNode definition, NodeScope scope, IRetrieveService retrieveService) {
        super(definition, scope);
        this.retrieveService = retrieveService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        List<String> knowledgeIds = resolveKnowledgeIds(params);
        KnowledgeSetting knowledgeSetting = params.getKnowledgeSetting();

        Object rawQuestion = scope().resolve(params.getQuestionReferenceAddress());
        String question = rawQuestion == null ? null : rawQuestion.toString();

        List<ParagraphRagVO> paragraphList = retrieveService.paragraphSearch(
                question, knowledgeIds, List.of(), knowledgeSetting);
        List<ParagraphRagVO> hitList = paragraphList.stream()
                .filter(ParagraphRagVO::returnIfSatisfied)
                .toList();

        int maxParagraphCharNumber = knowledgeSetting != null
                && knowledgeSetting.getMaxParagraphCharNumber() != null
                ? knowledgeSetting.getMaxParagraphCharNumber()
                : DEFAULT_MAX_PARAGRAPH_CHAR_NUMBER;

        detail().put(NodeField.QUESTION, question);
        detail().put(KnowledgeField.SHOW_KNOWLEDGE, params.getShowKnowledge());

        scope().write(NodeField.PARAGRAPH_LIST, paragraphList);
        scope().write(NodeField.IS_HIT_HANDLING_METHOD_LIST, hitList);
        scope().write(NodeField.DATA, CONTENT_INJECTOR.format(paragraphList, maxParagraphCharNumber));
        scope().write(NodeField.DIRECTLY_RETURN, joinHitContent(hitList));
    }

    /**
     * 检索范围可以是固定的知识库列表，也可以引用上游变量。
     */
    @SuppressWarnings("unchecked")
    private List<String> resolveKnowledgeIds(Params params) {
        if (!ValueType.referencing.name().equals(params.getSearchScopeType())) {
            return params.getKnowledgeIds();
        }
        Object value = scope().resolve(params.getSearchScopeReference());
        return value instanceof List<?> list ? (List<String>) list : params.getKnowledgeIds();
    }

    /**
     * 命中直接返回处理方式的段落内容拼接。
     */
    private String joinHitContent(List<ParagraphRagVO> hitList) {
        StringBuilder result = new StringBuilder();
        for (ParagraphRagVO paragraph : hitList) {
            String content = paragraph.getContent();
            if (content != null && !content.isEmpty()) {
                result.append("\n").append(content);
            }
        }
        return result.toString();
    }

    /**
     * 知识库搜索节点参数。
     */
    @Data
    public static class Params {
        private List<String> knowledgeIds;
        private KnowledgeSetting knowledgeSetting;
        private List<String> questionReferenceAddress;
        private String searchScopeType;
        private List<String> searchScopeReference;
        private Boolean showKnowledge;
    }
}
