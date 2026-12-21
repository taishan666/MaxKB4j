package com.maxkb4j.workflow.message;

import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.Map;

/**
 * 节点进度内容块：节点开始执行前发出，前端据此点亮节点。
 */
public final class ProgressContent extends Content {

    public ProgressContent(String id, NodeStatus status, NodeInfo nodeInfo, ContentPosition position) {
        super(id, ContentType.PROGRESS, status, nodeInfo, position);
    }

    @Override
    protected void writeOwnFields(Map<String, Object> target) {
        // 进度块除基类字段外无附加字段
    }
}
