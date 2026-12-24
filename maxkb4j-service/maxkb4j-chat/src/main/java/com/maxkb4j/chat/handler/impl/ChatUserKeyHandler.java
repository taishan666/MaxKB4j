package com.maxkb4j.chat.handler.impl;

import cn.dev33.satoken.stp.SaLoginModel;
import cn.hutool.core.util.StrUtil;
import com.maxkb4j.chat.handler.AuthHandler;
import com.maxkb4j.chat.util.ResponseProvider;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.api.ResultCode;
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
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

import java.util.List;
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
        // 门户「智能体后端 API 访问」开关控制对话用户 API Key 的全部对话接口
        if (!portalApi.isEnableApi()) {
            log.warn("API服务已关闭");
            ResponseProvider.write(response);
            return false;
        }
        if (!checkOrigin(response)) {
            return false;
        }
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

    /**
     * 门户开启跨域后按白名单校验 Origin：命中则回显来源，未命中直接拒绝。
     * <p>未开启跨域或请求未携带 Origin（非浏览器跨域调用）时不做校验。</p>
     */
    private boolean checkOrigin(HttpServletResponse response) {
        List<String> allowedOrigins = portalApi.getCorsAllowedOrigins();
        if (allowedOrigins == null) {
            return true;
        }
        String origin = WebUtil.getHeader(HttpHeaders.ORIGIN);
        if (StrUtil.isBlank(origin)) {
            return true;
        }
        if (!allowedOrigins.contains(origin)) {
            log.warn("Origin不在门户跨域白名单中: {}", origin);
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            WebUtil.renderJson(response, R.fail(ResultCode.REQ_REJECT));
            return false;
        }
        // ACAO 只能回显单个 Origin；多值逗号拼接会被浏览器直接判定跨域失败
        response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
        response.setHeader(HttpHeaders.VARY, "Origin");
        return true;
    }
}
