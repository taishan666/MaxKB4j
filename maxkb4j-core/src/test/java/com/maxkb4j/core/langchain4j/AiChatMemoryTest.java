package com.maxkb4j.core.langchain4j;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.service.memory.ChatMemoryService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 缺陷扫描报告 P1-14 的回归测试：
 * {@code withMessages} 在 chatId 为 null 时不得静默丢弃历史消息。
 */
class AiChatMemoryTest {

    @Test
    void nullChatIdRetainsHistoryAndFallsBackToDefaultId() {
        List<ChatMessage> history = List.of(UserMessage.from("上一句"), UserMessage.from("这一句"));

        AiChatMemory memory = AiChatMemory.withMessages(null, history);

        assertEquals(ChatMemoryService.DEFAULT, memory.id());
        assertEquals(history, memory.messages());
    }

    @Test
    void nullChatIdMemoryStillAcceptsNewMessages() {
        AiChatMemory memory = AiChatMemory.withMessages(null, List.of(UserMessage.from("上一句")));

        memory.add(UserMessage.from("这一句"));

        assertEquals(2, memory.messages().size());
    }

    @Test
    void nullMessagesDoesNotThrow() {
        AiChatMemory memory = AiChatMemory.withMessages("chat-1", null);

        assertEquals("chat-1", memory.id());
        assertTrue(memory.messages().isEmpty());
    }

    @Test
    void historyIsCopiedIntoMutableList() {
        List<ChatMessage> history = new ArrayList<>();
        history.add(UserMessage.from("上一句"));

        AiChatMemory memory = AiChatMemory.withMessages("chat-1", history);
        memory.add(UserMessage.from("这一句"));

        assertEquals(1, history.size());
        assertEquals(2, memory.messages().size());
    }

    @Test
    void nonNullChatIdIsUsedAsId() {
        AiChatMemory memory = AiChatMemory.withMessages("chat-1", List.of(UserMessage.from("上一句")));

        assertEquals("chat-1", memory.id());
        assertEquals(1, memory.messages().size());
    }
}
