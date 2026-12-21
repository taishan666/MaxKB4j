package com.maxkb4j.workflow.message;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.Map;

/**
 * 文本内容块。
 */
public final class TextContent extends Content {

    private final String content;

    public TextContent(String id, String content, NodeStatus status, NodeInfo nodeInfo, ContentPosition position) {
        super(id, ContentType.TEXT, status, nodeInfo, position);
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
