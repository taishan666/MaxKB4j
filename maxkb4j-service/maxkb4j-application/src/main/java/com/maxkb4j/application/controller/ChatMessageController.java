package com.maxkb4j.application.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.HistoricalConversation;
import com.maxkb4j.application.service.IApplicationChatInternalService;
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
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;


/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(AppConst.ADMIN_API)
public class ChatMessageController {

    private final IApplicationChatInternalService chatService;
    private final UserContext userContext;
    private final ClientIpResolver clientIpResolver;

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/workspace/default/application/{id}/open")
    public R<String> open(@PathVariable("id") String id) {
        return R.data(chatService.chatOpen(id, true));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/workspace/default/application/{id}/historical_conversation/{current}/{size}")
    public R<IPage<HistoricalConversation>> historicalConversation(@PathVariable("id") String id, @PathVariable("current") int current, @PathVariable("size") int size) {
        return R.data(chatService.historicalConversation(id, userContext.getUserId(), current, size));
    }

    @SaCheckLogin(type = LoginType.ADMIN)
    @PostMapping(path = "/chat_message/{chatId}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatMessageVO> chatMessage(@PathVariable String chatId, @RequestBody ChatParams params) {
        params.setChatId(chatId);
        ChatState chatState = ChatState.builder()
                .chatUserId(userContext.getUserId())
                .chatUserType(ChatUserType.PLATFORM_USER)
                .source(ChatSource.ONLINE)
                .ipAddress(clientIpResolver.getIp())
                .debug(true)
                .build();
        return Flux.create(sink -> {
            ResultCallback<ChatMessageVO> callback= new ResultCallback<>() {
                @Override
                public void onEvent(ChatMessageVO message) {
                    sink.next(message);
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
        });
    }
}
