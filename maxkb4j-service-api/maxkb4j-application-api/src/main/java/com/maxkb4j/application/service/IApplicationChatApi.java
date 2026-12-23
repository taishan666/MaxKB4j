package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ApplicationChatDTO;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.dto.ChatSimpleDTO;
import com.maxkb4j.application.dto.ShareChatDTO;
import com.maxkb4j.application.vo.ShareChatVO;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatUserType;

import java.util.Map;

public interface IApplicationChatApi {

    String chatOpen(String appId, boolean debug, String chatUserId);

    Object chatMessage(ChatParams chatParams, ChatState chatState);
    ChatResponse chatMessage(ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);
    /**
     * 装配管理端调试对话的执行上下文（当前管理员身份 + 客户端 IP + 对话用户）。
     * <p>依赖请求线程的上下文，须在请求线程调用，不可放进异步任务。</p>
     */
    ChatState buildChatState(String appId, String chatId,ChatUserType chatUserType, String chatUserId, ChatParams chatParams, boolean debug);


    Boolean deleteById(String chatId);

    /**
     * 清空指定用户在某应用下的历史会话（逻辑删除），对应 Python 版 HistoricalConversationView.BatchDelete。
     */
    boolean clearByApplicationAndUser(String appId, String chatUserId);

    IPage<ApplicationChatDTO> page(String appId, String userId, int current, int size);

    boolean updateConversationById(ChatSimpleDTO applicationChatDTO);

    boolean updateChat(String chatId, JSONObject chatVariable) ;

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
