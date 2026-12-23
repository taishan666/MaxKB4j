package com.maxkb4j.chat.controller;

import com.maxkb4j.application.dto.ShareChatDTO;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.application.vo.ShareChatVO;
import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatShareController {

    private final IApplicationChatApi chatApi;
    private final ChatApiService chatApiService;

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



}
