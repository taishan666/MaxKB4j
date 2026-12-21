package com.maxkb4j.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.maxkb4j.application.entity.ApplicationChatRecordEntity;
import com.maxkb4j.application.mapper.ApplicationChatRecordMapper;
import com.maxkb4j.common.domain.dto.ChatRecordDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 会话历史的滚动窗口缓存（Caffeine，进程内）。
 *
 * <ul>
 *   <li>历史是 append-only：每轮末尾追加一条已完成记录，旧记录不再变。</li>
 *   <li>只缓存最近 {@link #LIMIT} 条，且只存历史真正要用的字段：question（对应 problemText）+ messages。</li>
 *   <li>缓存缺失时回落 DB 并回填；记录定稿后 append / 按 id upsert；清历史时失效。</li>
 * </ul>
 *
 * <p>注意：Caffeine 是单进程缓存，跨 worker / 多实例不共享；当前部署形态为单实例。</p>
 * <p>作为 Spring 单例 Bean 使用，chatId 通过方法参数传入，避免可变实例状态。</p>
 */
@Component
@RequiredArgsConstructor
public class ChatHistory {

    /**
     * 最近多少条历史进上下文（若节点 dialogue_number 超过该值会喂不够）。
     */
    public static final int LIMIT = 5;

    /**
     * 缓存过期时间。
     */
    public static final Duration TIMEOUT = Duration.ofMinutes(30);

    /**
     * 缓存最大容量（会话数），超出后由 Caffeine 按策略淘汰。
     */
    private static final long MAXIMUM_SIZE = 9999;

    private static final String KEY_PREFIX = "chat_history:";
    private static final String CACHE_VERSION = "v1";

    private final ApplicationChatRecordMapper chatRecordMapper;
    private final Cache<String, List<ChatRecordDTO>> cache = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_SIZE)
            .expireAfterWrite(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
            .build();

    private String version() {
        return CACHE_VERSION;
    }

    private String key(String chatId) {
        return KEY_PREFIX + version() + ":" + chatId;
    }

    private ChatRecordDTO fromEntity(ApplicationChatRecordEntity entity) {
        ChatRecordDTO dto = new ChatRecordDTO();
        dto.setId(entity.getId());
        dto.setChatId(entity.getChatId());
        // 当前 Java 模型以 problem_text 承载 question。
        dto.setProblemText(entity.getProblemText());
        dto.setMessages(entity.getMessages());
        dto.setDetails(entity.getDetails());
        dto.setCreateTime(entity.getCreateTime());
        return dto;
    }

    private List<ChatRecordDTO> loadFromDb(String chatId) {
        LambdaQueryWrapper<ApplicationChatRecordEntity> query = new LambdaQueryWrapper<>();
        query.eq(ApplicationChatRecordEntity::getChatId, chatId)
                .orderByDesc(ApplicationChatRecordEntity::getCreateTime)
                .last("limit " + LIMIT);
        List<ApplicationChatRecordEntity> entities = chatRecordMapper.selectList(query);
        entities.sort(Comparator.comparing(ApplicationChatRecordEntity::getCreateTime,
                Comparator.nullsLast(Comparator.<Date>naturalOrder())));
        return entities.stream().map(this::fromEntity).collect(Collectors.toList());
    }

    private List<ChatRecordDTO> exclude(List<ChatRecordDTO> records, String excludeRecordId) {
        if (excludeRecordId == null) {
            return new ArrayList<>(records);
        }
        return records.stream()
                .filter(r -> !Objects.equals(String.valueOf(r.getId()), excludeRecordId))
                .collect(Collectors.toList());
    }

    /**
     * 读历史：命中缓存则还原，未命中从 DB 取最近 N 条并回填。
     *
     * @param chatId 会话 ID
     * @return 时间正序（旧→新）的历史记录
     */
    public List<ChatRecordDTO> load(String chatId) {
        return load(chatId, null);
    }

    /**
     * 读历史：命中缓存则还原，未命中从 DB 取最近 N 条并回填。
     *
     * @param chatId          会话 ID
     * @param excludeRecordId 重答 / Form 提交时，把当前这条从历史上下文里剔掉
     * @return 时间正序（旧→新）的历史记录
     */
    public List<ChatRecordDTO> load(String chatId, String excludeRecordId) {
        List<ChatRecordDTO> records = cache.get(key(chatId), k -> loadFromDb(chatId));
        return exclude(records, excludeRecordId);
    }

    /**
     * 记录定稿后追加进缓存；re_chat 复用同一 id 时先按 id 去重再追加，等价 upsert。
     * 未预热（缓存为空）则跳过，下次 load 会从 DB 重建。
     */
    public void append(String chatId, ApplicationChatRecordEntity chatRecord) {
        if (chatRecord == null) {
            // 记录缺失（未落库或已被清理）时缓存无从更新，交给下次 load 从 DB 重建
            return;
        }
        append(chatId, fromEntity(chatRecord));
    }

    /**
     * 记录定稿后追加进缓存；按 id upsert 并只保留最近 LIMIT 条。
     */
    public void append(String chatId, ChatRecordDTO chatRecord) {
        cache.asMap().computeIfPresent(key(chatId), (k, cached) -> {
            List<ChatRecordDTO> updated = new ArrayList<>(cached);
            updated.removeIf(r -> Objects.equals(
                    String.valueOf(r.getId()), String.valueOf(chatRecord.getId())));
            updated.add(chatRecord);
            if (updated.size() <= LIMIT) {
                return updated;
            }
            return new ArrayList<>(updated.subList(updated.size() - LIMIT, updated.size()));
        });
    }

    /**
     * 清历史时失效缓存。
     */
    public void clear(String chatId) {
        cache.invalidate(key(chatId));
    }
}
