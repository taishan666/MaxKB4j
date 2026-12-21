package com.maxkb4j.workflow.message;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.Map;

/**
 * 工具调用内容块：先推送调用参数，执行完再推送结果。
 */
public final class ToolContent extends Content {

    private final String name;
    private final String arguments;
    private final String content;

    public ToolContent(String id, String name, String arguments, String content,
                       NodeStatus status, NodeInfo nodeInfo, ContentPosition position) {
        super(id, ContentType.TOOL, status, nodeInfo, position);
        this.name = name;
        this.arguments = arguments;
        this.content = content;
    }

    public String name() {
        return name;
    }

    public String arguments() {
        return arguments;
    }

    public String content() {
        return content;
    }

    @Override
    protected void writeOwnFields(Map<String, Object> target) {
        target.put(CommonField.NAME, name);
        target.put(CommonField.ARGUMENTS, arguments);
        target.put(NodeField.CONTENT, content);
    }
}
