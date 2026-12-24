package com.maxkb4j.chat.controller;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ApplicationChatDTO;
import com.maxkb4j.application.dto.ApplicationChatRecordDTO;
import com.maxkb4j.application.dto.ChatSimpleDTO;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.application.service.IApplicationChatRecordApi;
import com.maxkb4j.application.service.IApplicationSpeechApi;
import com.maxkb4j.application.vo.ChatRecordVO;
import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.chat.service.KnowledgeRetrieveService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.StpKit;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatApiController {

    private final IApplicationSpeechApi applicationSpeechApi;
    private final IApplicationChatApi chatApi;
    private final IApplicationChatRecordApi chatRecordApi;
    private final ChatApiService chatApiService;
    private final KnowledgeRetrieveService knowledgeRetrieveService;

    @Operation(summary = "获取应用的会话ID", description = "获取应用的会话ID(首次对话前，需要调用该接口，生成对话ID)")
    @GetMapping("/application/{appId}/open")
    public R<String> chatOpen(@PathVariable String appId) {
        String userId = StpKit.USER.getLoginIdAsString();
        return R.data(chatApi.chatOpen(appId, false, userId));
    }

    @Operation(summary = "聊天对话", description = "聊天对话")
    @PostMapping(path = "/application/{id}/chat/{chatId}/chat_message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object chatMessage(@PathVariable String id, @PathVariable String chatId, @Valid @RequestBody ChatParams chatParams) {
        String userId = StpKit.USER.getLoginIdAsString();
        Object chatUserTypeValue = StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
        ChatUserType chatUserType = ChatUserType.fromKey(
                chatUserTypeValue == null ? null : chatUserTypeValue.toString());
        ChatState chatState = chatApi.buildChatState(id, chatId,chatUserType,userId, chatParams,false);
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
    public R<Boolean> updateConversation(@PathVariable String appId,@PathVariable String chatId, @RequestBody ChatSimpleDTO chatDTO) {
        chatApiService.checkChatOwner(appId,chatId);
        chatDTO.setId(chatId);
        return R.status(chatApi.updateConversationById(chatDTO));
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
        return R.status(chatApiService.vote(chatId, chatRecordId, chatRecord));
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

    /**
     * 知识库对外检索接口（对应 Python 的 knowledge/&lt;knowledge_id&gt;/retrieve），
     * 服务内部自行校验 API Key、Origin 与请求参数。
     */
    @Hidden
    @PostMapping(path = "/knowledge/{knowledgeId}/retrieve", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> retrieve(@PathVariable String knowledgeId, HttpServletRequest request) {
        KnowledgeRetrieveService.RetrieveResult result = knowledgeRetrieveService.retrieve(request, knowledgeId);
        return ResponseEntity.status(result.status())
                .headers(result.headers())
                .body(result.body());
    }

}
