package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.knowledge.consts.KnowledgeType;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.service.IDocumentService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.ValueCoercion;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;

/**
 * 知识库写入节点：把上游产出的文档批量写入知识库。
 *
 * <p>调试执行不落库，只把待写内容记进详情。</p>
 */
public class KnowledgeWriteNode extends WorkflowNode {

    /** 执行参数中知识库 id 的键。 */
    private static final String KNOWLEDGE_ID_PARAM = ParamField.KNOWLEDGE_ID;
    /** 执行参数中调试标记的键。 */
    private static final String DEBUG_PARAM = ParamField.DEBUG;

    private final IDocumentService documentService;

    public KnowledgeWriteNode(LfNode definition, NodeScope scope, IDocumentService documentService) {
        super(definition, scope);
        this.documentService = documentService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        Object value = scope().resolve(params.getDocumentList());
        detail().put(NodeField.WRITE_CONTENT, value);

        if (Boolean.TRUE.equals(scope().parameter(DEBUG_PARAM))) {
            return;
        }
        Object knowledgeId = scope().parameter(KNOWLEDGE_ID_PARAM);
        if (knowledgeId == null) {
            return;
        }
        // 引用值可能来自恢复的上下文（JSONArray，元素 JSONObject），需安全重建
        List<DocumentSimple> documents = ValueCoercion.toList(value, DocumentSimple.class);
        documentService.batchCreateDocs(knowledgeId.toString(), KnowledgeType.WORKFLOW, documents);
    }

    /**
     * 知识库写入节点参数。
     */
    @Data
    public static class Params {
        private List<String> documentList;
    }
}
