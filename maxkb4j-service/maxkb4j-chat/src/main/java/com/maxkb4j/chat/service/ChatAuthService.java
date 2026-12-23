package com.maxkb4j.chat.service;

import cn.dev33.satoken.exception.NotLoginException;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ApplicationAccessTokenDTO;
import com.maxkb4j.application.service.IApplicationAccessTokenApi;
import com.maxkb4j.chat.dto.ChatLoginDTO;
import com.maxkb4j.chat.dto.ChatUserLanguageDTO;
import com.maxkb4j.chat.dto.ChatUserPasswordDTO;
import com.maxkb4j.common.cache.SystemSettingStore;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.LoginException;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.common.util.RSAUtil;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.dto.ChatUserAuthDTO;
import com.maxkb4j.system.service.IChatUserApi;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 对话端认证服务：本地登录、退出登录与验证码。
 *
 * <p>对应 Python 版 {@code chat/views/v3/chat.py} 中的 {@code LocalLoginView}、{@code Logout}
 * 与 {@code CaptchaView}。登录成功后签发对话用户令牌（{@code chatUserType=CHAT_USER}），
 * 携带 accessToken 时同时写入应用作用域信息。</p>
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ChatAuthService {

    /**
     * 门户登录作用域（未携带 accessToken）。
     */
    private static final String PORTAL_SCOPE = "portal";

    /**
     * 应用登录作用域前缀，accessToken 参与键构造，避免不同应用互相影响失败计数与验证码。
     */
    private static final String CHAT_SCOPE_PREFIX = "chat_";

    private final IChatUserApi chatUserApi;
    private final IApplicationAccessTokenApi applicationAccessTokenApi;
    private final ChatTokenService chatTokenService;
    private final ChatLoginSecurity chatLoginSecurity;
    private final SystemSettingStore systemSettingStore;
    private final UserTokenRevokeCache tokenRevokeCache;

    /**
     * 对话用户本地登录。
     *
     * @param dto         登录报文
     * @param accessToken 应用访问令牌，为空时按门户登录处理
     * @return 包含 token 的结果
     */
    public Map<String, String> login(ChatLoginDTO dto, String accessToken) {
        ChatLoginDTO loginDTO = decrypt(dto);
        String username = loginDTO.getUsername();
        String password = loginDTO.getPassword();
        if (StringUtils.isBlank(username) || StringUtils.isBlank(password)) {
            throw new LoginException("login.user.not.exists");
        }
        ApplicationAccessTokenDTO applicationAccessToken = resolveAccessToken(accessToken);
        String key = policyKey(accessToken, username);
        chatLoginSecurity.checkLocked(key);
        if (chatLoginSecurity.needCaptcha(key)) {
            chatLoginSecurity.validateCaptcha(key, loginDTO.getCaptcha());
        }
        ChatUserAuthDTO chatUser = chatUserApi.authenticate(username, password);
        if (chatUser == null) {
            chatLoginSecurity.recordFailure(key);
            throw new LoginException("login.user.not.exists");
        }
        if (!Boolean.TRUE.equals(chatUser.getIsActive())) {
            throw new LoginException("login.user.disabled");
        }
        chatLoginSecurity.clear(key);
        Map<String, Object> extraData = new HashMap<>();
        extraData.put("chatUserType", ChatUserType.CHAT_USER.getKey());
        if (applicationAccessToken != null) {
            extraData.put("applicationId", applicationAccessToken.getApplicationId());
            extraData.put("accessToken", accessToken);
        }
        return Map.of("token", chatTokenService.issueChatUserToken(chatUser.getId(), extraData));
    }

    /**
     * 退出登录：撤销该对话用户的存量令牌。
     * <p>令牌为无状态 JWT，{@code logout()} 无法使已签发令牌失效，
     * 故记录撤销时间戳，由请求侧按令牌签发时间比对兜底失效。</p>
     */
    public boolean logout() {
        if (StpKit.USER.isLogin()) {
            tokenRevokeCache.revoke(StpKit.USER.getLoginIdAsString());
            StpKit.USER.logout();
        }
        return true;
    }

    /**
     * 获取登录验证码，未达到触发阈值时返回空串。
     *
     * @param username    用户名
     * @param accessToken 应用访问令牌，为空时按门户登录处理
     */
    public Map<String, String> captcha(String username, String accessToken) {
        resolveAccessToken(accessToken);
        String key = policyKey(accessToken, username);
        return Map.of("captcha", chatLoginSecurity.generateCaptcha(key));
    }

    /**
     * 校验 accessToken 是否有效，无效时抛出异常。
     */
    private ApplicationAccessTokenDTO resolveAccessToken(String accessToken) {
        if (StringUtils.isBlank(accessToken)) {
            return null;
        }
        ApplicationAccessTokenDTO applicationAccessToken = applicationAccessTokenApi.getByAccessToken(accessToken);
        if (applicationAccessToken == null) {
            throw new ApiException("application.token.invalid.or.disabled");
        }
        return applicationAccessToken;
    }

    /**
     * 构造策略键：作用域（门户或应用 accessToken）+ 用户名。
     */
    private String policyKey(String accessToken, String username) {
        String scope = StringUtils.isBlank(accessToken) ? PORTAL_SCOPE : CHAT_SCOPE_PREFIX + accessToken;
        return scope + "_" + StringUtils.defaultString(username);
    }

    /**
     * 存在 encryptedData 时以其解密结果为准。
     */
    private ChatLoginDTO decrypt(ChatLoginDTO dto) {
        if (dto == null || StringUtils.isBlank(dto.getEncryptedData())) {
            return dto;
        }
        try {
            String text = RSAUtil.rsaLongDecrypt(dto.getEncryptedData(), systemSettingStore.getPrivateKey());
            return JSON.parseObject(text, ChatLoginDTO.class);
        } catch (Exception e) {
            throw new LoginException("login.password.decrypt.error");
        }
    }

    /**
     * 切换当前对话用户语言。
     *
     * @param dto 语言报文
     */
    public boolean switchLanguage(ChatUserLanguageDTO dto) {
        String chatUserId = currentChatUserId();
        return chatUserApi.switchLanguage(chatUserId, dto == null ? null : dto.getLanguage());
    }

    /**
     * 修改当前对话用户口令，成功后存量令牌（含其他设备）全部失效，并退出当前会话。
     *
     * @param dto 口令报文（支持 encryptedData 整体加密）
     */
    public boolean resetCurrentUserPassword(ChatUserPasswordDTO dto) {
        String chatUserId = currentChatUserId();
        ChatUserPasswordDTO data = decryptPassword(dto);
        boolean updated = chatUserApi.resetCurrentUserPassword(chatUserId, currentSource(),
                data.getPassword(), data.getRePassword());
        if (updated) {
            // 令牌为无状态 JWT，口令变更后需显式撤销，令旧口令签发的登录态立即失效
            tokenRevokeCache.revoke(chatUserId);
            StpKit.USER.logout();
        }
        return updated;
    }

    /**
     * 当前登录的对话用户ID，非对话用户令牌按未登录处理。
     */
    private String currentChatUserId() {
        Object chatUserType = StpKit.USER.isLogin() ? StpKit.USER.getExtra("chatUserType") : null;
        if (chatUserType == null || !ChatUserType.CHAT_USER.getKey().equals(chatUserType.toString())) {
            throw new NotLoginException(I18nUtil.get("login.not.login"), StpKit.USER.getLoginType(),
                    NotLoginException.NOT_TOKEN);
        }
        return StpKit.USER.getLoginIdAsString();
    }

    /**
     * 令牌中的登录来源，未携带时返回 null。
     */
    private String currentSource() {
        Object source = StpKit.USER.getExtra("source");
        return source == null ? null : source.toString();
    }

    /**
     * 存在 encryptedData 时以其解密结果为准。
     */
    private ChatUserPasswordDTO decryptPassword(ChatUserPasswordDTO dto) {
        if (dto == null) {
            return new ChatUserPasswordDTO();
        }
        if (StringUtils.isBlank(dto.getEncryptedData())) {
            return dto;
        }
        try {
            String text = RSAUtil.rsaLongDecrypt(dto.getEncryptedData(), systemSettingStore.getPrivateKey());
            JSONObject data = JSON.parseObject(text);
            ChatUserPasswordDTO decrypted = new ChatUserPasswordDTO();
            decrypted.setPassword(data.getString("password"));
            String rePassword = data.getString("re_password");
            decrypted.setRePassword(rePassword != null ? rePassword : data.getString("rePassword"));
            return decrypted;
        } catch (Exception e) {
            throw new ApiException("user.password.decrypt.error");
        }
    }

}
