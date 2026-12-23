package com.maxkb4j.chat.handler.impl;

import com.maxkb4j.application.dto.ApplicationAccessTokenDTO;
import com.maxkb4j.application.service.IApplicationAccessTokenApi;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.chat.handler.AuthHandler;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.chat.util.ResponseProvider;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.common.util.WebUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatAnonymousTokenHandler implements AuthHandler {

    private final IApplicationAccessTokenApi applicationAccessTokenApi;
    private final ClientIpResolver clientIpResolver;

    @Override
    public boolean handle(HttpServletResponse response) {
        String accessToken = (String) StpKit.USER.getExtra(ChatUserAuth.ACCESS_TOKEN);
        ApplicationAccessTokenDTO token = applicationAccessTokenApi.getByAccessToken(accessToken);
        if (token == null || !token.getIsActive()) {
            log.warn("accessToken不合法或被禁用");
            ResponseProvider.write(response);
            return false;
        }
        if (Boolean.TRUE.equals(token.getWhiteActive())
                && (token.getWhiteList() == null || !token.getWhiteList().contains(clientIpResolver.getIp()))) {
            log.warn("当前IP不在应用访问白名单中");
            ResponseProvider.write(response);
            return false;
        }
        return true;
    }

    @Override
    public boolean support(HttpServletRequest request) {
        String tokenValue = WebUtil.getTokenValue(request);
        if (Objects.isNull(tokenValue)) {
            return false;
        }
        StpKit.USER.setTokenValue(tokenValue);
        Object chatUserType = StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
        return ChatUserType.ANONYMOUS_USER.getKey().equals(chatUserType);
    }
}
