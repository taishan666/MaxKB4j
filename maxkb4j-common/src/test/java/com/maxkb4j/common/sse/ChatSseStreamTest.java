package com.maxkb4j.common.sse;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import org.junit.jupiter.api.Test;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class ChatSseStreamTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final ChatParams chatParams = ChatParams.builder().chatId("chat-1").chatRecordId("record-1").build();

    @Test
    void completesWithDoneSignalAfterBusinessEvents() {
        ChatMessageVO message = new ChatMessageVO();
        message.setChatId("chat-1");
        Flux<ServerSentEvent<String>> flux = ChatSseStream.of(chatParams, callback -> {
            callback.onEvent(message);
            callback.onComplete();
            return new CompletableFuture<>();
        });

        List<ServerSentEvent<String>> events = flux.collectList().block(TIMEOUT);

        assertThat(events).hasSize(2);
        assertThat(JSON.parseObject(events.get(0).data()).getString("chatId")).isEqualTo("chat-1");
        assertThat(events.get(1).data()).isEqualTo("[DONE]");
    }

    @Test
    void emitsFailureFrameThenDoneWhenBusinessFails() {
        Flux<ServerSentEvent<String>> flux = ChatSseStream.of(chatParams, callback -> {
            callback.onError(new IllegalStateException("模型不可用"));
            return new CompletableFuture<>();
        });

        List<ServerSentEvent<String>> events = flux.collectList().block(TIMEOUT);

        assertThat(events).hasSize(2);
        JSONObject failure = JSON.parseObject(events.get(0).data());
        assertThat(failure.getString("chatId")).isEqualTo("chat-1");
        assertThat(failure.getString("chatRecordId")).isEqualTo("record-1");
        JSONObject content = failure.getJSONArray("content").getJSONObject(0);
        assertThat(content.getString("type")).isEqualTo("FAILURE");
        assertThat(content.getString("content")).isEqualTo("模型不可用");
        assertThat(events.get(1).data()).isEqualTo("[DONE]");
    }

    @Test
    void terminatesOnlyOnceWhenCallbackReportsErrorAfterComplete() {
        Flux<ServerSentEvent<String>> flux = ChatSseStream.of(chatParams, callback -> {
            callback.onComplete();
            callback.onError(new IllegalStateException("迟到的异常"));
            return new CompletableFuture<>();
        });

        List<ServerSentEvent<String>> events = flux.collectList().block(TIMEOUT);

        assertThat(events).hasSize(1);
        assertThat(events.get(0).data()).isEqualTo("[DONE]");
    }

    @Test
    void reportsStarterFailureAsFailureFrame() {
        Function<ResultCallback<ChatMessageVO>, Future<?>> starter = callback -> {
            throw new IllegalStateException("启动即失败");
        };

        List<ServerSentEvent<String>> events = ChatSseStream.of(chatParams, starter).collectList().block(TIMEOUT);

        assertThat(events).hasSize(2);
        assertThat(JSON.parseObject(events.get(0).data()).getJSONArray("content").getJSONObject(0).getString("content"))
                .isEqualTo("启动即失败");
        assertThat(events.get(1).data()).isEqualTo("[DONE]");
    }

    @Test
    void sendsHeartbeatCommentsWhileWaitingAndStillTerminates() throws Exception {
        AtomicReference<ResultCallback<ChatMessageVO>> callbackRef = new AtomicReference<>();
        Flux<ServerSentEvent<String>> flux = ChatSseStream.of(chatParams, callback -> {
            callbackRef.set(callback);
            return new CompletableFuture<>();
        }, Duration.ofMillis(50));

        CompletableFuture<List<ServerSentEvent<String>>> collected = flux.collectList().toFuture();
        Thread.sleep(200);
        callbackRef.get().onComplete();
        List<ServerSentEvent<String>> events = collected.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        assertThat(events).anySatisfy(event -> assertThat(event.comment()).isEqualTo("ping"));
        assertThat(events.get(events.size() - 1).data()).isEqualTo("[DONE]");
    }

    @Test
    void cancelsBusinessTaskWhenClientDisconnects() {
        CompletableFuture<Void> task = new CompletableFuture<>();

        ChatSseStream.of(chatParams, callback -> task).subscribe().dispose();

        assertThat(task.isCancelled()).isTrue();
    }
}
