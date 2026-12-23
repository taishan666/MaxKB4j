package com.maxkb4j.chat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ApplicationChatDTO;
import com.maxkb4j.application.dto.ApplicationChatRecordDTO;
import com.maxkb4j.application.dto.ShareChatDTO;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.application.service.IApplicationChatRecordApi;
import com.maxkb4j.application.service.IApplicationSpeechApi;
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
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.dto.ChatUserApiKeyDTO;
import com.maxkb4j.system.service.IChatUserApiKeyApi;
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

    private final IApplicationSpeechApi applicationSpeechApi;
    private final ChatEmbedService chatEmbedService;
    private final IApplicationChatApi chatApi;
    private final IApplicationChatRecordApi chatRecordApi;
    private final ChatApiService chatApiService;
    private final ChatMcpService chatMcpService;
    private final KnowledgeMcpService knowledgeMcpService;
    private final IChatUserApiKeyApi chatUserApiKeyApi;


    @Operation(summary = "聊天对话", description = "聊天对话")
    @PostMapping(path = "/application/{id}/chat/{chatId}/chat_message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object chatMessage(@PathVariable String id, @PathVariable String chatId, @Valid @RequestBody ChatParams chatParams) {
        chatParams.setChatId(chatId);
        String userId = StpKit.USER.getLoginIdAsString();
        Object chatUserTypeValue = StpKit.USER.getExtra("chatUserType");
        ChatUserType chatUserType = ChatUserType.fromKey(
                chatUserTypeValue == null ? null : chatUserTypeValue.toString());
        ChatState chatState = chatApi.buildChatState(id, chatUserType,userId, chatParams,false);
        return chatApi.chatMessage(chatParams,chatState);
    }


    @Hidden
    @GetMapping("/application/{appId}/chat/{current}/{size}")
    public R<IPage<ApplicationChatDTO>> historicalConversation(@PathVariable String appId,@PathVariable int current, @PathVariable int size) {
        // 分页 size 上限，防止单请求拉全表
        int maxSize = 100;
        size = Math.min(size, maxSize);
        return R.data(chatApiService.historicalConversation(appId,current, size));
    }

    @Hidden
    @GetMapping("/application/{appId}/chat/{chatId}/chat_record/{chatRecordId}")
    public R<ChatRecordVO> historicalConversation(@PathVariable String appId,@PathVariable String chatId, @PathVariable String chatRecordId) {
        chatApiService.checkChatOwner(appId,chatId);
        return R.data(chatRecordApi.getChatRecordVO(appId,chatId, chatRecordId));
    }

    @Hidden
    @PutMapping("/application/{appId}/chat/{chatId}")
    public R<Boolean> updateConversation(@PathVariable String appId,@PathVariable String chatId, @RequestBody ApplicationChatDTO chatDTO) {
        chatApiService.checkChatOwner(appId,chatId);
        chatDTO.setId(chatId);
        return R.status(chatApi.updateDtoById(chatDTO));
    }

    @Hidden
    @DeleteMapping("/application/{appId}/chat/{chatId}")
    public R<Boolean> deleteConversation(@PathVariable String appId,@PathVariable String chatId) {
        chatApiService.checkChatOwner(appId,chatId);
        return R.status(chatApi.deleteById(chatId));
    }

    @Hidden
    @DeleteMapping("/application/{appId}/chat/clear")
    public R<Boolean> clearConversation(@PathVariable String appId) {
        return R.data(chatApiService.clearConversation(appId));
    }

    @Hidden
    @GetMapping("/application/{appId}/chat/{chatId}/chat_record/{current}/{size}")
    public R<IPage<ChatRecordVO>> historicalConversationRecord(@PathVariable String appId,@PathVariable String chatId, @PathVariable int current, @PathVariable int size) {
        // 分页 size 上限，防止单请求拉全表
        int maxSize = 1000;
        size = Math.min(size, maxSize);
        chatApiService.checkChatOwner(appId,chatId);
        return R.data(chatRecordApi.chatRecordPage(chatId, current, size));
    }

    @Hidden
    @PutMapping("/application/{appId}/chat/{chatId}/chat_record/{chatRecordId}/vote")
    public R<Boolean> updateConversation(@PathVariable String appId,@PathVariable String chatId, @PathVariable String chatRecordId, @RequestBody ApplicationChatRecordDTO chatRecord) {
        chatApiService.checkChatOwner(appId,chatId);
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
        chatApiService.checkChatOwner(appId,chatId);
        return R.data(chatApi.shareChat(appId, chatId, dto));
    }

    @Hidden
    @GetMapping("/share/{id}")
    public R<ShareChatVO> shareChat(@PathVariable String id) {
        return R.data(chatApi.shareChat(id));
    }

    /**
     * 获取当前对话用户的 API Key，不存在时自动生成。
     * <p>对应 MaxKB 的 {@code ChatUserApiKeyView.get}。</p>
     */
    @Operation(summary = "获取对话用户API Key", description = "获取当前对话用户的API Key，不存在时自动生成")
    @GetMapping("/api_key")
    public R<ChatUserApiKeyDTO> getApiKey() {
        return R.data(chatUserApiKeyApi.getApiKey(chatApiService.currentChatUserId()));
    }

    /**
     * 重新生成当前对话用户的 API Key，作废已有 API Key。
     * <p>对应 MaxKB 的 {@code ChatUserApiKeyView.post}。</p>
     */
    @Operation(summary = "创建对话用户API Key", description = "重新生成当前对话用户的API Key，作废已有API Key")
    @PostMapping("/api_key")
    public R<ChatUserApiKeyDTO> createApiKey() {
        return R.data(chatUserApiKeyApi.generateApiKey(chatApiService.currentChatUserId()));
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
