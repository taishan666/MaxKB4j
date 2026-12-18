package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;

import com.alibaba.fastjson.JSON;
import com.maxkb4j.common.util.ObjectUtil;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Position;
import com.maxkb4j.workflow.message.TextContent;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;

/**
 * 直接回复节点：把引用变量或模板内容作为回答输出。
 *
 * <p>{@code isResult} 关闭时只把回答写进上下文供下游引用，不向用户输出内容块。</p>
 */
public class DirectReplyNode extends WorkflowNode {

    /** 引用模式：回答取自 {@code fields} 指向的变量。 */
    private static final String REPLY_TYPE_REFERENCING = FormField.FORM_FIELD_TYPE_REFERENCING;
    /** 引用变量解析不到时的占位值。 */
    private static final String NONE = Defaults.NONE;

    public DirectReplyNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        String answer = REPLY_TYPE_REFERENCING.equals(params.getReplyType())
                ? resolveReference(params.getFields())
                : scope().renderPrompt(params.getContent());

        boolean isResult = Boolean.TRUE.equals(params.getIsResult());
        scope().write(NodeField.ANSWER, answer);
        detail().put(NodeField.IS_RESULT, isResult);
        if (isResult) {
            detail().put(NodeField.ANSWER, answer);
            emit(new TextContent(id(), answer, NodeStatus.SUCCESS, nodeInfo(), Position.of(id())));
        }
    }

    private String resolveReference(List<String> fields) {
        Object value = scope().resolve(fields);
        if (value == null) {
            return NONE;
        }
        return ObjectUtil.isSimpleType(value) ? value.toString() : JSON.toJSONString(value);
    }

    /**
     * 直接回复节点参数。
     */
    @Data
    public static class Params {
        private String replyType;
        private List<String> fields;
        private String content;
        private Boolean isResult;
    }
}
