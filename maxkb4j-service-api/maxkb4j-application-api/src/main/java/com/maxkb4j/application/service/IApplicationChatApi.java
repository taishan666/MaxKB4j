package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ApplicationChatDTO;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.dto.ShareChatDTO;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.application.vo.ShareChatVO;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public interface IApplicationChatApi {

    String chatOpen(String appId, boolean debug, String chatUserId);

    ChatResponse chatMessage(ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);
    ChatResponse chatMessage(ApplicationVO application,ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);

    /**
     * 异步执行对话，返回该任务的 Future；调用方可在客户端断连时 cancel(true)
     * 中断底层执行线程。正常/异常收尾仍通过 callback 的 onComplete/onError 传递。
     * <p>HTTP 入口须先调用 {@link #checkChatAccess} 完成准入校验。</p>
     */
    CompletableFuture<Void> chatMessageAsync(ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);

    CompletableFuture<Void> chatMessageAsync(ApplicationVO application,ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);

    /**
     * 装配管理端调试对话的执行上下文（当前管理员身份 + 客户端 IP + 对话用户）。
     * <p>依赖请求线程的上下文，须在请求线程调用，不可放进异步任务。</p>
     */
    ChatState buildChatState(String appId, ChatParams chatParams,boolean debug);

    /**
     * 客户端入口准入校验：会话已存在时必须属于当前应用与当前对话用户（不存在视为新会话，惰性创建）；
     * 带回的对话记录必须存在且属于该会话。不通过抛 {@code ApiException}，此时响应尚未开始。
     * <p>内部嵌套调用（子应用 / 触发器 / MCP）不走此校验。</p>
     */
    ApplicationVO checkChatAccess(ChatParams chatParams, ChatState chatState);

    void checkChatLimit(ChatState chatState);

    Boolean deleteById(String chatId);

    IPage<ApplicationChatDTO> page(String appId, String userId, int current, int size);

    boolean clear(String appId, String userId);

    boolean updateDtoById(ApplicationChatDTO applicationChatDTO);

    /**
     * 判断会话是否属于指定应用下的指定用户（用于防止越权访问他人会话）
     */
    boolean isOwnedBy(String chatId, String appId, String userId);


    Map<String, String> shareChat(String id, String chatId, ShareChatDTO dto);

    ShareChatVO shareChat(String id);

    /**
     * 取消该会话下所有正在运行的工作流，对应 Python 版 CancelWorkflowView。
     * 没有运行中的工作流时也返回成功（幂等）。
     */
    JSONObject cancelChatMessage(String id, String chatId);
}
