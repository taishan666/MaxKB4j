package com.maxkb4j.workflow.message;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内容块在执行树中的位置。
 *
 * <p>{@code children} 用于嵌套场景：循环节点把每轮迭代的块包一层
 * {@code Position(循环节点id, 迭代下标, 子块位置)}，表单续跑时前端据此定位暂停点。</p>
 */
public record Position(String id, Integer index, Position children) {

    public static Position of(String id) {
        return new Position(id, null, null);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put(RuntimeDetailField.INDEX, index);
        map.put(CommonField.CHILDREN, children == null ? null : children.toMap());
        return map;
    }
}
