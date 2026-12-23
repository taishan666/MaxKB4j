package com.maxkb4j.chat.controller;

import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.system.dto.ChatUserApiKeyDTO;
import com.maxkb4j.system.service.IChatUserApiKeyApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatApiKeyController {

    private final ChatApiService chatApiService;
    private final IChatUserApiKeyApi chatUserApiKeyApi;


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



}
