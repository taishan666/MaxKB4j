package com.maxkb4j.common.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内容块在执行树中的位置。
 *
 * <p>{@code children} 用于嵌套场景：循环节点把每轮迭代的块包一层
 * {@code ContentPosition(循环节点id, 迭代下标, 子块位置)}，表单续跑时前端据此定位暂停点。</p>
 */
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class ContentPosition {

    private String id;
    private Integer index;
    private ContentPosition children;

    public static ContentPosition of(String id) {
        return new ContentPosition(id, null, null);
    }

    /**
     * 对外序列化的唯一出口，键名与前端约定的线格式一致。
     */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("index", index);
        map.put("children", children == null ? null : children.toMap());
        return map;
    }
}
