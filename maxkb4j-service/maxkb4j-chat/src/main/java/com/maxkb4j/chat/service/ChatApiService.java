package com.maxkb4j.chat.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.service.IApplicationAccessTokenApi;
import com.maxkb4j.application.service.IApplicationChatRecordApi;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.application.service.IApplicationApi;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.chat.dto.McpRequest;
import com.maxkb4j.chat.dto.McpResponse;
import com.maxkb4j.common.constant.MessageType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.LoginException;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.common.util.WebUtil;
import com.maxkb4j.system.service.IChatUserApi;
import com.maxkb4j.system.vo.ChatUserProfileVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service
public class ChatApiService {

    private final IApplicationAccessTokenApi applicationAccessTokenApi;
    private final IApplicationApi applicationApi;
    private final IApplicationChatApi applicationChatApi;
    private final IApplicationChatRecordApi applicationChatRecordApi;
    private final ChatTokenService chatTokenService;
    private final ClientIpResolver clientIpResolver;
    private final IChatUserApi chatUserApi;


    public String authToken(JSONObject params) {
        if (params==null||params.isEmpty()) {
            return null;
        }
        String accessToken = params.getString(ChatUserAuth.ACCESS_TOKEN);
        ApplicationAccessTokenDTO accessTokenEntity = applicationAccessTokenApi.getByAccessToken(accessToken);
        if (accessTokenEntity == null) {
            throw new ApiException("application.not.found");
        }
        List<String> whiteList = accessTokenEntity.getWhiteList();
        if (Boolean.TRUE.equals(accessTokenEntity.getWhiteActive())
                && (whiteList == null || !whiteList.contains(clientIpResolver.getIp()))) {
            throw new ApiException("application.access.white.list.required");
        }
        String chatUserId = IdWorker.get32UUID();
        String tokenValue = WebUtil.getTokenValue();
        if (StringUtils.isNotBlank(tokenValue)) {
            StpKit.USER.setTokenValue(tokenValue);
            if (StpKit.USER.isLogin()) {
                chatUserId = StpKit.USER.getLoginIdAsString();
            }
        }
        Map<String, Object> extraData = new HashMap<>();
        extraData.put(ChatUserAuth.CHAT_USER_TYPE, ChatUserType.ANONYMOUS_USER.getKey());
        extraData.put(ChatUserAuth.ACCESS_TOKEN, accessToken);
        return chatTokenService.issueAnonymousToken(chatUserId, extraData);
    }

    public ApplicationVO appProfile(String appId) {
        ApplicationAccessTokenDTO appAccessToken = applicationAccessTokenApi.getByAppId(appId);
        ApplicationVO application = applicationApi.appProfile(appId);
        if (appAccessToken != null && application != null) {
            application.setLanguage(appAccessToken.getLanguage());
            application.setShowSource(appAccessToken.getShowSource());
            application.setShowExec(appAccessToken.getShowExec());
        }
        return application;
    }

    /**
     * 获取当前对话用户详情。
     * <p>仅登录态对话用户（chatUserType=CHAT_USER）有资料；匿名令牌、应用 API Key
     * 以及用户已被删除的场景与 MaxKB 一致返回空对象。</p>
     */
    public ChatUserProfileVO chatUserProfile() {
        if (!StpKit.USER.isLogin()) {
            return new ChatUserProfileVO();
        }
        Object chatUserType = StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
        if (chatUserType == null || !ChatUserType.CHAT_USER.getKey().equals(chatUserType.toString())) {
            return new ChatUserProfileVO();
        }
        Object source = StpKit.USER.getExtra(ChatUserAuth.SOURCE);
        return chatUserApi.chatUserProfile(StpKit.USER.getLoginIdAsString(),
                source == null ? null : source.toString());
    }

    /**
     * 获取当前登录的对话用户ID。
     * <p>仅登录态对话用户（chatUserType=CHAT_USER）拥有 API Key，匿名令牌与应用 API Key 无权调用。</p>
     */
    public String currentChatUserId() {
        if (!StpKit.USER.isLogin()) {
            throw new LoginException("login.not.login");
        }
        Object chatUserType = StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
        if (chatUserType == null || !ChatUserType.CHAT_USER.getKey().equals(chatUserType.toString())) {
            throw new LoginException("login.not.login");
        }
        return StpKit.USER.getLoginIdAsString();
    }

    public IPage<ApplicationChatDTO> historicalConversation(String appId,int current, int size) {
        String userId = StpKit.USER.getLoginIdAsString();
        return applicationChatApi.page(appId, userId, current, size);
    }

    /**
     * 清空当前聊天用户在指定应用下的历史会话，对应 Python 版 HistoricalConversationView.BatchDelete。
     */
    public boolean clearConversation(String appId) {
        String userId = StpKit.USER.getLoginIdAsString();
        return applicationChatApi.clearByApplicationAndUser(appId, userId);
    }

    /**
     * 校验会话属于当前聊天用户，防止越权读取/修改/删除他人会话（IDOR）。
     */
    public void checkChatOwner(String appId,String chatId) {
        String userId = StpKit.USER.getLoginIdAsString();
        if (StringUtils.isBlank(appId) || StringUtils.isBlank(userId)
                || !applicationChatApi.isOwnedBy(chatId, appId, userId)) {
            throw new ApiException("common.record.not.exists");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean updateConversation(String chatId, String chatRecordId, ApplicationChatRecordDTO chatRecord) {
        chatRecord.setChatId(chatId);
        chatRecord.setId(chatRecordId);
        applicationChatRecordApi.updateDtoById(chatRecord);
        List<ApplicationChatRecordDTO> chatRecordEntities = applicationChatRecordApi.listVoteStatusByChatId(chatId);
        ApplicationChatDTO chatDTO = new ApplicationChatDTO();
        chatDTO.setId(chatId);
        int starNum = (int) chatRecordEntities.stream().filter(item -> "0".equals(item.getVoteStatus())).count();
        int trampleNum = (int) chatRecordEntities.stream().filter(item -> "1".equals(item.getVoteStatus())).count();
        chatDTO.setStarNum(starNum);
        chatDTO.setTrampleNum(trampleNum);
        return applicationChatApi.updateDtoById(chatDTO);
    }

    public McpResponse mcpHandle(ApplicationApiKeyDTO apiKey, McpRequest req) {
        McpResponse resp = new McpResponse();
        resp.id = req.id;
        try {
            switch (req.method) {
                case "initialize" -> resp.result = Map.of(
                        "protocolVersion", "2025-06-18",
                        "serverInfo", Map.of(
                                "name", "MaxKb4j",
                                "description", "MaxKb4j is a knowledge-based AI assistant",
                                "url", "https://gitee.com/taisan/MaxKB4j"
                        ),
                        "capabilities", Map.of("tools", Map.of())
                );
                case "notifications/initialized", "ping" -> resp.result = Map.of();
                case "tools/list" -> {
                    ApplicationSimple app = applicationApi.getAppSimpleById(apiKey.getApplicationId());
                    resp.result = Map.of("tools", List.of(
                            Map.of(
                                    "name", String.format("agent_%s", apiKey.getApplicationId()),
                                    "description", app.getName() + " - " + app.getDesc(),
                                    "inputSchema", Map.of(
                                            "type", "object",
                                            "properties", Map.of("message", Map.of("type", "string", "description", "The message to send to the AI.")),
                                            "required", List.of("message")
                                    )
                            )
                    ));
                }
                case "tools/call" -> {
                    JSONObject args = req.params == null ? null : req.params.getJSONObject("arguments");
                    String message = args == null ? null : args.getString("message");
                    if (message == null || message.isBlank()) {
                        resp.error = Map.of("code", -32602, "message", "Invalid params: 'arguments.message' is required");
                        break;
                    }
                    String chatId = applicationChatApi.chatOpen(apiKey.getApplicationId(), false,"123456789");
                    ChatParams params = ChatParams.builder()
                            .message(InputMessage.builder().type(MessageType.QUESTION).content(message).build())
                            .reChat(false)
                            .stream(false)
                            .chatId(chatId)
                            .build();
                    ChatState chatState = ChatState.builder()
                            .appId(apiKey.getApplicationId())
                            // 以 API Key 实体 id 作为稳定 chatUserId：同一 Key 的调用共享同一统计行，
                            // accessNum 每日上限对 MCP 调用生效，也不会每次调用都新增统计行（客户数趋势虚高）
                            .chatUserId(apiKey.getId())
                            .chatUserType(ChatUserType.APPLICATION_API_KEY)
                            .source(ChatSource.API_CALL)
                            .build();
                    ChatResponse chatResponse = applicationChatApi.chatMessage(params, chatState, null);
                    Map<String, Object> content = Map.of("type", "text", "text", chatResponse.getAnswer());
                    resp.result = Map.of("content", List.of(content));
                }
                case null, default -> resp.error = Map.of("code", -32601, "message", "Method not supported");
            }
        } catch (Exception e) {
            resp.error = Map.of("code", -32000, "message", e.getMessage() == null ? "" : e.getMessage());
        }
        return resp;
    }
}
