package com.maxkb4j.chat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.service.*;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.application.vo.ChatRecordVO;
import com.maxkb4j.application.vo.ShareChatVO;
import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.chat.service.ChatEmbedService;
import com.maxkb4j.chat.service.ChatMcpService;
import com.maxkb4j.chat.service.KnowledgeMcpService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.sse.ChatSseStream;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.common.util.StpKit;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatApiController {

    private final IApplicationAccessTokenApi applicationAccessTokenApi;
    private final IApplicationSpeechApi applicationSpeechApi;
    private final ChatEmbedService chatEmbedService;
    private final IApplicationChatApi chatApi;
    private final IApplicationChatRecordApi chatRecordApi;
    private final ChatApiService chatApiService;
    private final ClientIpResolver clientIpResolver;
    private final ChatMcpService chatMcpService;
    private final KnowledgeMcpService knowledgeMcpService;


    @Hidden
    @GetMapping("/profile")
    public R<JSONObject> profile(String accessToken) {
        ApplicationAccessTokenDTO appAccessToken = applicationAccessTokenApi.getByAccessToken(accessToken);
        if (appAccessToken == null) {
            return R.fail(I18nUtil.get("application.app.not.found"));
        }
        JSONObject result = new JSONObject();
        result.put("authentication", appAccessToken.getAuthentication());
        return R.data(result);
    }

    @Hidden
    @GetMapping("/chat_user/profile")
    public R<JSONObject> userProfile() {
        return R.data(new JSONObject());
    }

    @Operation(summary = "获取应用相关信息", description = "获取应用相关信息")
    @GetMapping("/application/{appId}/profile")
    public R<ApplicationVO> appProfile(@PathVariable String appId) {
        return R.data(chatApiService.appProfile(appId));
    }


    @Hidden
    @PostMapping("/auth/anonymous")
    public R<String> auth(@RequestBody JSONObject params) {
        return R.data(chatApiService.authToken(params));
    }


    @Operation(summary = "获取应用的会话ID", description = "获取应用的会话ID(首次对话前，需要调用该接口，生成对话ID)")
    @GetMapping("/open")
    public R<String> chatOpen() {
        String appId = (String) StpKit.USER.getExtra("applicationId");
        String userId = StpKit.USER.getLoginIdAsString();
        return R.data(chatApi.chatOpen(appId, false, userId));
    }

    @Operation(summary = "聊天对话", description = "聊天对话")
    @PostMapping(path = "/application/{appId}/chat/{chatId}/chat_message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object chatMessage(@PathVariable String appId, @PathVariable String chatId, @Valid @RequestBody ChatParams params) {
        String userId = StpKit.USER.getLoginIdAsString();
        params.setChatId(chatId);
        ChatState chatState = ChatState.builder()
                .appId(appId)
                .chatUserId(userId)
                .chatUserType(ChatUserType.ANONYMOUS_USER)
                .source(ChatSource.ONLINE)
                .ipAddress(clientIpResolver.getIp())
                .build();
        chatApi.checkChatAccess(params, chatState);
        if (Boolean.TRUE.equals(params.getStream())) {
            return ChatSseStream.of(params, callback -> chatApi.chatMessageAsync(params, chatState, callback));
        }
        ChatResponse chatResponse = chatApi.chatMessage(params, chatState, null);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(R.data(chatResponse));
    }


    @Hidden
    @GetMapping("/application/{appId}/chat/{current}/{size}")
    public R<IPage<ApplicationChatDTO>> historicalConversation(@PathVariable String appId,@PathVariable int current, @PathVariable int size) {
        // 分页 size 上限，防止单请求拉全表
        int maxSize = 100;
        size = Math.min(size, maxSize);
        return R.data(chatApiService.historicalConversation(current, size));
    }

    @Hidden
    @GetMapping("/application/{appId}/chat/{chatId}/chat_record/{chatRecordId}")
    public R<ChatRecordVO> historicalConversation(@PathVariable String appId,@PathVariable String chatId, @PathVariable String chatRecordId) {
        chatApiService.checkChatOwner(chatId);
        return R.data(chatRecordApi.getChatRecordVO(appId,chatId, chatRecordId));
    }

    @Hidden
    @PutMapping("/application/{appId}/chat/{chatId}")
    public R<Boolean> updateConversation(@PathVariable String appId,@PathVariable String chatId, @RequestBody ApplicationChatDTO chatDTO) {
        chatApiService.checkChatOwner(chatId);
        chatDTO.setId(chatId);
        return R.status(chatApi.updateDtoById(chatDTO));
    }

    @Hidden
    @DeleteMapping("/application/{appId}/chat/{chatId}")
    public R<Boolean> deleteConversation(@PathVariable String appId,@PathVariable String chatId) {
        chatApiService.checkChatOwner(chatId);
        return R.status(chatApi.deleteById(chatId));
    }

    @Hidden
    @GetMapping("/application/{appId}/chat/{chatId}/{current}/{size}")
    public R<IPage<ChatRecordVO>> historicalConversationRecord(@PathVariable String appId,@PathVariable String chatId, @PathVariable int current, @PathVariable int size) {
        // 分页 size 上限，防止单请求拉全表
        int maxSize = 100;
        size = Math.min(size, maxSize);
        chatApiService.checkChatOwner(chatId);
        return R.data(chatRecordApi.chatRecordPage(chatId, current, size));
    }

    @Hidden
    @PutMapping("/application/{appId}/chat/{chatId}/chat_record/{chatRecordId}/vote")
    public R<Boolean> updateConversation(@PathVariable String appId,@PathVariable String chatId, @PathVariable String chatRecordId, @RequestBody ApplicationChatRecordDTO chatRecord) {
        chatApiService.checkChatOwner(chatId);
        return R.status(chatApiService.updateConversation(chatId, chatRecordId, chatRecord));
    }

    @Hidden
    @PostMapping("/application/{appId}/speech_to_text")
    public R<String> speechToText(@PathVariable String appId,MultipartFile file) throws IOException {
        return R.data(applicationSpeechApi.speechToText(appId, file, false));
    }


    @Hidden
    @PostMapping("/application/{appId}/text_to_speech")
    public ResponseEntity<byte[]> textToSpeech(@PathVariable String appId,@RequestBody JSONObject data) {
        // 设置 HTTP 响应头
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("audio/mp3"));
        return new ResponseEntity<>(applicationSpeechApi.textToSpeech(appId, data, false), headers, HttpStatus.OK);
    }

    @Hidden
    @PostMapping("/application/{appId}/chat/{chatId}/share_chat")
    public R<Map<String, String>> shareChat(@PathVariable String appId, @PathVariable String chatId, @Valid @RequestBody ShareChatDTO dto) {
        // 仅允许会话属主为当前用户所属应用创建分享链接，防止分享他人会话内容
        chatApiService.checkChatOwner(chatId);
        return R.data(chatApi.shareChat(appId, chatId, dto));
    }

    @Hidden
    @GetMapping("/share/{id}")
    public R<ShareChatVO> shareChat(@PathVariable String id) {
        return R.data(chatApi.shareChat(id));
    }



    /**
     * 嵌入第三方
     *
     * @param params 参数
     */
    @Hidden
    @GetMapping("/embed")
    @SaIgnore
    public ResponseEntity<String> embed(
            @NotBlank @RequestParam String protocol,
            @NotBlank @RequestParam String host,
            @NotBlank @RequestParam String token,
            @RequestParam Map<String, Object> params) {
        return ResponseEntity.ok()
                .header("Content-Type", "text/javascript; charset=utf-8")
                .body(chatEmbedService.embed(protocol, host, token, params));
    }



    /**
     * 应用 MCP 协议端点
     * 返回类型随请求而变：普通 JSON-RPC 响应、202 空响应或 SSE 流，故不指定 produces。
     */
    @Hidden
    @PostMapping("/application/{applicationId}/mcp")
    public Object mcp(@PathVariable String applicationId,HttpServletRequest request) {
        return toResponse(chatMcpService.handle(request, applicationId));
    }

    /**
     * 应用作用域 MCP 端点（对应 Python 的 application/&lt;application_id&gt;/mcp）。
     */
    @Hidden
    @PostMapping("/application/{applicationId}/mcp")
    public Object applicationMcp(@PathVariable String applicationId, HttpServletRequest request) {
        return toResponse(chatMcpService.handle(request, applicationId));
    }

    @Hidden
    @PostMapping(path = "/knowledge/{knowledgeId}/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> knowledgeMcp(@PathVariable String knowledgeId, HttpServletRequest request) {
        KnowledgeMcpService.McpResult result = knowledgeMcpService.handle(request, knowledgeId);
        return ResponseEntity.status(result.status())
                .headers(result.headers())
                .body(result.body());
    }

    private Object toResponse(ChatMcpService.McpResult result) {
        if (result.emitter() != null) {
            return ResponseEntity.status(result.status())
                    .headers(result.headers())
                    .body(result.emitter());
        }
        return ResponseEntity.status(result.status())
                .headers(result.headers())
                .body(result.body());
    }

}
