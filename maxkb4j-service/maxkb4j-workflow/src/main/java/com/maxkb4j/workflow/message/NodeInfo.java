package com.maxkb4j.workflow.message;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 产出该内容块的节点信息。
 */
public record NodeInfo(String id, String name, NodeStatus status) {

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("status", status == null ? null : status.getStatus());
        return map;
    }
}
