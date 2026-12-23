package com.maxkb4j.chat.handler.impl;

import cn.dev33.satoken.stp.SaLoginModel;
import cn.hutool.core.util.StrUtil;
import com.maxkb4j.chat.handler.AuthHandler;
import com.maxkb4j.chat.util.ResponseProvider;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.common.util.WebUtil;
import com.maxkb4j.system.dto.ChatUserApiKeyDTO;
import com.maxkb4j.system.dto.ChatUserAuthDTO;
import com.maxkb4j.system.service.IChatUserApi;
import com.maxkb4j.system.service.IChatUserApiKeyApi;
import com.maxkb4j.system.service.IPortalApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 对话用户 API Key 认证，对应 MaxKB 的 {@code ChatUserKey}。
 * <p>API Key 不区分登录方式，校验 Key、关联对话用户及门户 API 开关后建立对话用户会话。</p>
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class ChatUserKeyHandler implements AuthHandler {

    private final IChatUserApiKeyApi chatUserApiKeyApi;
    private final IChatUserApi chatUserApi;
    private final IPortalApi portalApi;

    @Override
    public boolean handle(HttpServletResponse response) {
        String secretKey = WebUtil.getTokenValue();
        if (StrUtil.isBlank(secretKey)) {
            log.warn("对话用户API Key不存在");
            ResponseProvider.write(response);
            return false;
        }
        ChatUserApiKeyDTO apiKey = chatUserApiKeyApi.getBySecretKey(secretKey);
        if (apiKey == null || !Boolean.TRUE.equals(apiKey.getIsActive())) {
            log.warn("对话用户API Key不合法或被禁用");
            ResponseProvider.write(response);
            return false;
        }
        ChatUserAuthDTO chatUser = chatUserApi.getChatUserById(apiKey.getUserId());
        if (chatUser == null || !Boolean.TRUE.equals(chatUser.getIsActive())) {
            log.warn("对话用户不存在或被禁用");
            ResponseProvider.write(response);
            return false;
        }
        // 门户「智能体后端 API 访问」开关控制对话用户 API Key 的全部对话接口
        if (!portalApi.isEnableApi()) {
            log.warn("API服务已关闭");
            ResponseProvider.write(response);
            return false;
        }
        SaLoginModel loginModel = new SaLoginModel();
        loginModel.setExtra(ChatUserAuth.CHAT_USER_TYPE, ChatUserType.CHAT_USER.getKey());
        if (StrUtil.isNotBlank(chatUser.getSource())) {
            loginModel.setExtra(ChatUserAuth.SOURCE, chatUser.getSource());
        }
        StpKit.USER.login(chatUser.getId(), loginModel);
        return true;
    }

    @Override
    public boolean support(HttpServletRequest request) {
        String tokenValue = WebUtil.getTokenValue(request);
        return Objects.nonNull(tokenValue) && tokenValue.startsWith(AppConst.CHAT_KEY_PREFIX);
    }
}
