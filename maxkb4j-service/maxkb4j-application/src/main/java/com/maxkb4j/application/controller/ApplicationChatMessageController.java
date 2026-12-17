package com.maxkb4j.application.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ChatDTO;
import com.maxkb4j.application.dto.HistoricalConversation;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.application.service.IApplicationChatInternalService;
import com.maxkb4j.application.service.IApplicationChatRecordInternalService;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.util.ClientIpResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;


/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
public class ApplicationChatMessageController {

    private static final String DONE_SIGNAL = "[DONE]";

    private final IApplicationChatRecordInternalService chatRecordService;
    private final IApplicationChatInternalService chatService;
    private final UserContext userContext;
    private final ClientIpResolver clientIpResolver;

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


    @SaCheckLogin(type = LoginType.ADMIN)
    @PostMapping(path = "/application/{id}/chat/{chatId}/chat_message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> chatMessage(@PathVariable String id, @PathVariable String chatId, @RequestBody ChatParams params) {
        params.setChatId(chatId);
        String chatUserId=userContext.getUserId();
        ChatState chatState = ChatState.builder()
                .appId(id)
                .chatUserId(chatUserId)
                .chatUserType(ChatUserType.SYSTEM_USER)
                .chatUser(resolveChatUser(ChatUserType.SYSTEM_USER,chatUserId,params.getFormData()))
                .chatUserGroup(new JSONObject())
                .source(ChatSource.ONLINE)
                .ipAddress(clientIpResolver.getIp())
                .build();
        return Flux.<ServerSentEvent<String>>create(sink -> {
            ResultCallback<ChatMessageVO> callback= new ResultCallback<>() {
                @Override
                public void onEvent(ChatMessageVO message) {
                    sink.next(sse(JSON.toJSONString(message)));
                }

                @Override
                public void onComplete() {
                    sink.complete();
                }

                @Override
                public void onError(Throwable e) {
                    sink.error(e);
                }
            };
            // 异步执行业务逻辑
            chatService.chatMessageAsync(params, chatState, callback);
        }).concatWithValues(sse(DONE_SIGNAL));
    }

    private ServerSentEvent<String> sse(String data) {
        return ServerSentEvent.<String>builder().data(data).build();
    }

    private JSONObject resolveChatUser(ChatUserType chatUserType,String chatUserId,Map<String, Object> formData){
        if (ChatUserType.CHAT_USER.equals(chatUserType)){
            return new JSONObject();
        }
        if (formData!=null&&formData.containsKey("asker")){
            Object asker = formData.get("asker");
            if (asker instanceof String){
                return new JSONObject(Map.of("id", chatUserId,"username", asker));
            }else if (asker instanceof JSONObject){
                return (JSONObject)asker;
            }
        }
        return new JSONObject(Map.of("id", chatUserId,"username", "游客"));
    }
}
