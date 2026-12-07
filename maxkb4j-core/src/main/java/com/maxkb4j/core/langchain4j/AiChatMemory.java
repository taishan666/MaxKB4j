package com.maxkb4j.core.langchain4j;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.service.memory.ChatMemoryService;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

import static dev.langchain4j.internal.ValidationUtils.ensureNotNull;

@Slf4j
public class AiChatMemory implements ChatMemory {
    private final Object id;
    private final List<ChatMessage> messages;


    private AiChatMemory(Builder builder) {
        this.id = ensureNotNull(builder.id, "id");
        this.messages = builder.messages != null ? builder.messages : new ArrayList<>();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static AiChatMemory withMessages(Object chatId, List<ChatMessage> messages) {
        // 必须拷贝为可变列表：调用方传入的可能是不可变列表，且本实例后续要 add()
        List<ChatMessage> historyMessages = messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        if (chatId == null) {
            // 回退到默认 id 而非丢弃历史：会话 ID 缺失时上下文仍需保留，否则模型表现为「不记得上一句」
            log.warn("chatId is null, falling back to the default chat memory id; {} history message(s) retained",
                    historyMessages.size());
            return builder().messages(historyMessages).build();
        }
        return builder().id(chatId).messages(historyMessages).build();
    }

    @Override
    public Object id() {
        return id;
    }

    @Override
    public void add(ChatMessage message) {
        if (message instanceof SystemMessage) {
            // langchain4j 每轮对话都会重新注入系统消息：先移除旧系统消息再插入，
            // 避免系统消息随轮次无限累积造成 token 膨胀与上下文污染
            messages.removeIf(m -> m instanceof SystemMessage);
            messages.addFirst(message);
        } else {
            messages.add(message);
        }
    }

    @Override
    public List<ChatMessage> messages() {
        return messages;
    }

    @Override
    public void clear() {
    }

    public static class Builder {

        private Object id = ChatMemoryService.DEFAULT;
        private List<ChatMessage> messages;

        /**
         * @param id The ID of the {@link ChatMemory}.
         *           If not provided, a "default" will be used.
         * @return builder
         */
        public Builder id(Object id) {
            this.id = id;
            return this;
        }


        public Builder messages(List<ChatMessage> messages) {
            this.messages = messages;
            return this;
        }

        public AiChatMemory build() {
            return new AiChatMemory(this);
        }
    }
}
