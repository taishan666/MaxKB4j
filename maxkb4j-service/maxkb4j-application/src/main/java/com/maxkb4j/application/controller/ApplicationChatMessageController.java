package com.maxkb4j.application.controller;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ChatDTO;
import com.maxkb4j.application.dto.HistoricalConversation;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.application.service.IApplicationChatRecordService;
import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.sse.ChatSseStream;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
public class ApplicationChatMessageController {

    private final IApplicationChatRecordService chatRecordService;
    private final IApplicationChatService chatService;
    private final UserContext userContext;

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/application/{id}/open")
    public R<String> open(@PathVariable("id") String id) {
        return R.data(chatService.chatOpen(id, true,userContext.getUserId()));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/application/{id}/historical_conversation/{current}/{size}")
    public R<IPage<HistoricalConversation>> historicalConversation(@PathVariable("id") String id, @PathVariable("current") int current, @PathVariable("size") int size) {
        return R.data(chatService.historicalConversation(id, userContext.getUserId(), current, size));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @PutMapping("/application/{id}/historical_conversation/{chatId}")
    public R<Boolean> historicalConversation(@PathVariable String id, @PathVariable String chatId, @RequestBody ChatDTO dto) {
        ApplicationChatEntity chatEntity= new ApplicationChatEntity();
        chatEntity.setId(chatId);
        chatEntity.setSummary(dto.getSummary());
        return R.data(chatService.updateById(chatEntity));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @DeleteMapping("/application/{id}/historical_conversation/{chatId}")
    public R<Boolean> historicalConversation(@PathVariable String id, @PathVariable String chatId) {
        ApplicationChatEntity chatEntity= new ApplicationChatEntity();
        chatEntity.setApplicationId(id);
        chatEntity.setId(chatId);
        chatEntity.setIsDeleted(true);
        return R.data(chatService.updateById(chatEntity));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @PostMapping("/application/{id}/historical_conversation_record/{chatId}/{chatRecordId}/truncate")
    public R<Boolean> historicalConversation(@PathVariable String id, @PathVariable String chatId,  @PathVariable String chatRecordId) {
        return R.data(chatRecordService.removeById(chatRecordId));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @PostMapping("/application/{id}/chat/{chatId}/cancel_chat_message")
    public R<JSONObject> cancelChatMessage(@PathVariable String id, @PathVariable String chatId) {
        return R.data(chatService.cancelChatMessage(id,chatId));
    }


    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @PostMapping(path = "/application/{id}/chat/{chatId}/chat_message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Object chatMessage(@PathVariable String id, @PathVariable String chatId, @Valid @RequestBody ChatParams chatParams) {
        chatParams.setChatId(chatId);
        ChatState chatState = chatService.buildChatState(id, chatParams,true);
        ApplicationVO application=chatService.checkChatAccess(chatParams, chatState);
        chatService.checkChatLimit(chatState);
        if (Boolean.FALSE.equals(chatParams.getStream())) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(R.data(chatService.chatMessage(application,chatParams, chatState, null)));

        }
        return ChatSseStream.of(chatParams, callback -> chatService.chatMessageAsync(application,chatParams, chatState, callback));
    }
}
