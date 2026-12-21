package com.maxkb4j.workflow.message;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.Map;

/**
 * 推理（思考）内容块。
 */
public final class ReasoningContent extends Content {

    private final String content;

    public ReasoningContent(String id, String content, NodeStatus status, NodeInfo nodeInfo, ContentPosition position) {
        super(id, ContentType.REASONING, status, nodeInfo, position);
        this.content = content;
    }

    public String content() {
        return content;
    }

    @Override
    protected void writeOwnFields(Map<String, Object> target) {
        target.put(NodeField.CONTENT, content);
    }
}
