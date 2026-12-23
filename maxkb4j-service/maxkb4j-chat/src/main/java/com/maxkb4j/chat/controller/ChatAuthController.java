package com.maxkb4j.chat.controller;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.chat.dto.ChatLoginDTO;
import com.maxkb4j.chat.dto.ChatUserLanguageDTO;
import com.maxkb4j.chat.dto.ChatUserPasswordDTO;
import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.chat.service.ChatAuthService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatAuthController {

    private final ChatApiService chatApiService;
    private final ChatAuthService chatAuthService;

    @Hidden
    @PostMapping("/auth/anonymous")
    public R<String> auth(@RequestBody JSONObject params) {
        return R.data(chatApiService.authToken(params));
    }

    /**
     * 对话用户本地登录。
     *
     * @param dto         登录报文（支持 encryptedData 整体加密）
     * @param accessToken 应用访问令牌，为空时按门户登录处理
     */
    @Hidden
    @PostMapping("/auth/login")
    public R<Map<String, String>> login(@RequestBody ChatLoginDTO dto,
                                        @RequestParam(required = false) String accessToken) {
        return R.data(chatAuthService.login(dto, accessToken));
    }

    /**
     * 对话用户退出登录。
     */
    @Hidden
    @PostMapping("/auth/logout")
    public R<Boolean> logout() {
        return R.status(chatAuthService.logout());
    }

    /**
     * 获取登录验证码，未达到触发阈值时 captcha 为空串。
     *
     * @param username    用户名
     * @param accessToken 应用访问令牌，为空时按门户登录处理
     */
    @Hidden
    @GetMapping("/captcha")
    public R<Map<String, String>> captcha(@RequestParam(required = false) String username,
                                          @RequestParam(required = false) String accessToken) {
        return R.data(chatAuthService.captcha(username, accessToken));
    }

    /**
     * 切换当前对话用户语言。
     *
     * @param dto 语言报文
     */
    @Hidden
    @PostMapping("/chat_user/current/language")
    public R<Boolean> language(@RequestBody ChatUserLanguageDTO dto) {
        return R.status(chatAuthService.switchLanguage(dto));
    }

    /**
     * 修改当前对话用户口令，成功后需重新登录。
     *
     * @param dto 口令报文（支持 encryptedData 整体加密）
     */
    @Hidden
    @PostMapping("/chat_user/current/reset_password")
    public R<Boolean> resetPassword(@RequestBody ChatUserPasswordDTO dto) {
        return R.status(chatAuthService.resetCurrentUserPassword(dto));
    }


}
