package com.maxkb4j.application.util;

import com.maxkb4j.common.domain.vo.MessageContent;

/**
 * 内容块聚合策略：将同一 id、类型的流式内容块合并为一个内容块。
 */
@FunctionalInterface
public interface ContentAggregator {

    /**
     * 合并内容块。
     *
     * @param prev  已聚合的内容块
     * @param chunk 新到达的内容块
     * @return 合并后的内容块
     */
    MessageContent aggregate(MessageContent prev, MessageContent chunk);
}
