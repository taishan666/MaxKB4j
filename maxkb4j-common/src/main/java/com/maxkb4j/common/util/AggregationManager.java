package com.maxkb4j.common.util;

import com.alibaba.fastjson.JSON;
import com.maxkb4j.common.domain.vo.MessageContent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 聚合管理器
 * 管理内容块的聚合，将相同 id 和类型的内容合并。
 *
 * <p>由 Python 版转换而来：Content 对应 {@link MessageContent}，字典序列化由 FastJSON 完成。
 */
public class AggregationManager {

    private final Map<String, Integer> keyToIndex = new HashMap<>();
    private final List<MessageContent> contents = new ArrayList<>();

    /**
     * 获取聚合后的内容列表（对应 Python 的 contents 属性）。
     */
    public List<MessageContent> getContents() {
        return contents;
    }

    public void aggregate(List<MessageContent> chunks) {
        for (MessageContent chunk : chunks) {
            aggregate(chunk);
        }
    }

    /**
     * 聚合内容块：可聚合的类型按 id + 类型合并分片，不可聚合的类型（表单等）本身就是完整块，原样保留。
     *
     * @param chunk 内容块
     */
    public void aggregate(MessageContent chunk) {
        if (chunk == null) {
            return;
        }
        if (!AggregatorFactory.isAggregatable(chunk)) {
            contents.add(chunk);
            return;
        }
        String key = buildKey(chunk);
        Integer idx = keyToIndex.get(key);
        if (idx == null) {
            // 新 key
            keyToIndex.put(key, contents.size());
            contents.add(chunk);
        } else {
            // 已存在，聚合
            MessageContent prev = contents.get(idx);
            ContentAggregator aggregator = AggregatorFactory.getAggregator(prev.getType());
            contents.set(idx, aggregator.aggregate(prev, chunk));
        }
    }

    /**
     * 聚合字典形式的内容块（如消息队列里的数据），规则与 {@link #aggregate(MessageContent)} 相同。
     *
     * @param data 内容块的字典形式
     */
    public void aggregateDict(Map<String, Object> data) {
        MessageContent chunk = AggregatorFactory.contentFromMap(data);
        if (chunk != null) {
            aggregate(chunk);
        }
    }

    /**
     * 清空聚合器。
     */
    public void clear() {
        contents.clear();
        keyToIndex.clear();
    }

    /**
     * 获取所有聚合后的内容（字典格式，对应 Python 的 get_contents()）。
     *
     * @return 内容字典列表
     */
    public List<Map<String, Object>> getContentDicts() {
        List<Map<String, Object>> result = new ArrayList<>(contents.size());
        for (MessageContent content : contents) {
            result.add(JSON.parseObject(JSON.toJSONString(content)));
        }
        return result;
    }

    private String buildKey(MessageContent chunk) {
        // Python: f"{chunk.id}_{chunk.type.value if hasattr(chunk.type, 'value') else chunk.type}"
        // Java 侧 type 为 ContentType 字符串常量，无需再取枚举 value。
        return chunk.getId() + "_" + chunk.getType();
    }
}
