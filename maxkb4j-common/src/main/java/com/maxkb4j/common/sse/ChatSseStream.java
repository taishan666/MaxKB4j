package com.maxkb4j.common.sse;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.common.constant.ContentType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.MessageContent;
import com.maxkb4j.common.domain.vo.ResultCallback;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * 对话 SSE 流：把业务侧的 {@link ResultCallback} 桥接成 {@code Flux<ServerSentEvent<String>>}。
 *
 * <p>收尾约定：
 * <ul>
 *   <li>业务完成 → 下发 {@code [DONE]} 后正常结束；业务异常 → 先下发一条 FAILURE 数据帧再发 {@code [DONE]}，
 *       流以正常结束收尾，客户端始终能拿到终止信号（不让异常直接掐断流）。</li>
 *   <li>等待业务消息期间按固定间隔下发 SSE 注释心跳，避免空闲期被网关/代理判定超时断开。</li>
 *   <li>客户端断开时取消业务任务（{@link Future#cancel(boolean)}），避免工作流在无人接收时继续跑完。</li>
 * </ul>
 */
public final class ChatSseStream {

    private static final String DONE_SIGNAL = "[DONE]";
    private static final String HEARTBEAT_COMMENT = "ping";
    private static final Duration HEARTBEAT_INTERVAL = Duration.ofSeconds(15);

    private ChatSseStream() {
    }

    /**
     * @param chatState 对话入参，用于失败帧回填 chatId / chatRecordId
     * @param starter    启动业务执行并返回任务句柄；入参为业务侧回调
     */
    public static Flux<ServerSentEvent<String>> of(ChatParams chatParams,ChatState chatState,
                                                   Function<ResultCallback<ChatMessageVO>, Future<?>> starter) {
        return of(chatParams,chatState, starter, HEARTBEAT_INTERVAL);
    }

    static Flux<ServerSentEvent<String>> of(ChatParams chatParams,
                                            ChatState chatState,
                                            Function<ResultCallback<ChatMessageVO>, Future<?>> starter,
                                            Duration heartbeatInterval) {
        Sinks.Empty<Void> terminated = Sinks.empty();
        Flux<ServerSentEvent<String>> frames = Flux
                .<ServerSentEvent<String>>create(sink -> start(chatParams,chatState, starter, sink, terminated), FluxSink.OverflowStrategy.BUFFER)
                .doFinally(signal -> terminated.tryEmitEmpty());
        Flux<ServerSentEvent<String>> heartbeats = Flux.interval(heartbeatInterval, heartbeatInterval)
                .map(tick -> ServerSentEvent.<String>builder().comment(HEARTBEAT_COMMENT).build())
                .takeUntilOther(terminated.asMono());
        return Flux.merge(frames, heartbeats);
    }

    private static void start(ChatParams chatParams,ChatState chatState,
                              Function<ResultCallback<ChatMessageVO>, Future<?>> starter,
                              FluxSink<ServerSentEvent<String>> sink,
                              Sinks.Empty<Void> terminated) {
        AtomicBoolean closed = new AtomicBoolean();
        AtomicReference<Future<?>> task = new AtomicReference<>();
        sink.onCancel(() -> {
            closed.set(true);
            Future<?> running = task.get();
            if (running != null) {
                running.cancel(true);
            }
        });
        ResultCallback<ChatMessageVO> callback = new ResultCallback<>() {
            @Override
            public void onEvent(ChatMessageVO message) {
                if (!closed.get()) {
                    sink.next(data(JSON.toJSONString(message)));
                }
            }

            @Override
            public void onComplete() {
                terminate(sink, closed, terminated, () -> sink.next(data(DONE_SIGNAL)));
            }

            @Override
            public void onError(Throwable e) {
                terminate(sink, closed, terminated, () -> {
                    sink.next(data(JSON.toJSONString(failureFrame(chatParams,chatState, e))));
                    sink.next(data(DONE_SIGNAL));
                });
            }
        };
        try {
            task.set(starter.apply(callback));
        } catch (Throwable e) {
            callback.onError(e);
        }
    }

    private static void terminate(FluxSink<ServerSentEvent<String>> sink, AtomicBoolean closed,
                                  Sinks.Empty<Void> terminated, Runnable emit) {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        // 先停心跳再发终止帧，避免收尾后再冒出注释帧
        terminated.tryEmitEmpty();
        emit.run();
        sink.complete();
    }

    private static ChatMessageVO failureFrame(ChatParams chatParams,ChatState chatState, Throwable e) {
        String chatId = chatState.getChatId();
        String chatRecordId = chatParams.getChatRecordId();
        MessageContent content = MessageContent.builder()
                .id(IdWorker.get32UUID())
                .type(ContentType.FAILURE)
                // 与工作流输出帧保持同一线格式：失败块靠 type 区分，status 沿用 SUCCESS
                .status("SUCCESS")
                .content(e.getMessage() == null ? e.toString() : e.getMessage())
                .chatId(chatId)
                .chatRecordId(chatRecordId)
                .build();
        ChatMessageVO message = new ChatMessageVO();
        message.setChatId(chatId);
        message.setChatRecordId(chatRecordId);
        message.setContent(List.of(content));
        return message;
    }

    private static ServerSentEvent<String> data(String payload) {
        return ServerSentEvent.<String>builder().data(payload).build();
    }
}
