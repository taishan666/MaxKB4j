package com.maxkb4j.application.util;

import com.alibaba.fastjson.JSON;
import com.maxkb4j.common.constant.ContentType;
import com.maxkb4j.common.domain.vo.MessageContent;

import java.util.Map;
import java.util.Set;

/**
 * 聚合器工厂：判断内容块是否可聚合、按类型获取聚合策略、字典转内容块。
 */
public final class AggregatorFactory {

    private static final Set<String> AGGREGATABLE_TYPES = Set.of(
            ContentType.TOOL, ContentType.TEXT, ContentType.REASONING, ContentType.PROGRESS);

    /**
     * 默认聚合策略：拼接 content / arguments，其余字段保留首块信息，
     * status、name 等以最后到达的非空值为准（使流式结束状态得以保留）。
     */
    private static final ContentAggregator CONCAT_AGGREGATOR = (prev, chunk) -> MessageContent.builder()
            .id(prev.getId())
            .type(prev.getType())
            .status(chunk.getStatus() != null ? chunk.getStatus() : prev.getStatus())
            .content(concat(prev.getContent(), chunk.getContent()))
            .name(chunk.getName() != null ? chunk.getName() : prev.getName())
            .arguments(concat(prev.getArguments(), chunk.getArguments()))
            .chatId(prev.getChatId())
            .chatRecordId(prev.getChatRecordId())
            .nodeInfo(prev.getNodeInfo() != null ? prev.getNodeInfo() : chunk.getNodeInfo())
            .position(prev.getPosition() != null ? prev.getPosition() : chunk.getPosition())
            .build();

    private AggregatorFactory() {
    }

    /**
     * 内容块是否可聚合。
     */
    public static boolean isAggregatable(MessageContent chunk) {
        return chunk != null && chunk.getType() != null && AGGREGATABLE_TYPES.contains(chunk.getType());
    }

    /**
     * 按类型获取聚合器；当前各类型共用拼接策略，后续可按 type 扩展不同实现。
     */
    public static ContentAggregator getAggregator(String type) {
        return CONCAT_AGGREGATOR;
    }

    /**
     * 字典转内容块，无法解析时返回 null。
     */
    public static MessageContent contentFromMap(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return null;
        }
        try {
            return JSON.parseObject(JSON.toJSONString(data), MessageContent.class);
        } catch (Exception e) {
            return null;
        }
    }

    private static String concat(String a, String b) {
        if (a == null || a.isEmpty()) {
            return b;
        }
        if (b == null || b.isEmpty()) {
            return a;
        }
        return a + b;
    }
}
