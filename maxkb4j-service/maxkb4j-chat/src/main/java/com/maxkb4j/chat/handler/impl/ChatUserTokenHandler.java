package com.maxkb4j.chat.handler.impl;

import cn.dev33.satoken.jwt.StpLogicJwtForStateless;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.chat.handler.AuthHandler;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.enums.ChatUserType;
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
public class ChatUserTokenHandler implements AuthHandler {

    private final UserTokenRevokeCache tokenRevokeCache;

    @Override
    public boolean handle(HttpServletResponse response) {
        String userId = StpKit.USER.getLoginIdAsString();
        // 无状态 JWT 下退出登录、禁用用户都无法使已签发令牌失效，按撤销缓存比对令牌签发时间兜底
        tokenRevokeCache.assertNotRevoked(userId, StpKit.USER.getTokenValue(), (StpLogicJwtForStateless) StpKit.USER);
        return true;
    }

    @Override
    public boolean support(HttpServletRequest request) {
        String tokenValue = WebUtil.getTokenValue(request);
        if (Objects.isNull(tokenValue)) {
            return false;
        }
        StpKit.USER.setTokenValue(tokenValue);
        String chatUserType = (String) StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
        return ChatUserType.CHAT_USER.getKey().equals(chatUserType);
    }
}
