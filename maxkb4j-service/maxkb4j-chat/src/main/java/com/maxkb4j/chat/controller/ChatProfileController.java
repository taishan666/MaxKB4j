package com.maxkb4j.chat.controller;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ApplicationAccessTokenDTO;
import com.maxkb4j.application.service.IApplicationAccessTokenApi;
import com.maxkb4j.application.service.IApplicationApi;
import com.maxkb4j.application.vo.ApplicationProfileVO;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.chat.service.ChatApiService;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.auth.constants.Edition;
import com.maxkb4j.common.cache.SystemSettingStore;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.util.WebUtil;
import com.maxkb4j.system.vo.ChatUserProfileVO;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatProfileController {

    /**
     * 本地登录方式。
     */
    private static final String LOCAL_LOGIN = "LOCAL";

    /**
     * 登录失败锁定阈值默认值（应用未配置认证参数时使用）。
     */
    private static final int DEFAULT_MAX_ATTEMPTS = 1;

    private static final String THEME_COLOR = "theme_color";

    private static final String HEADER_FONT_COLOR = "header_font_color";

    private final IApplicationAccessTokenApi applicationAccessTokenApi;
    private final IApplicationApi applicationApi;
    private final ChatApiService chatApiService;
    private final SystemSettingStore systemSettingStore;


    /**
     * 获取应用认证信息（对话端登录页所需），对应 MaxKB 的 {@code ChatAuthProfile}。
     *
     * <p>accessToken 不存在或未启用时返回 404；社区版无第三方登录平台、应用主题与授权体系，
     * 相应字段返回默认值。</p>
     */
    @Hidden
    @GetMapping("/profile")
    public R<JSONObject> profile(String accessToken) {
        // 兼容 MaxKB 前端的 access_token 查询参数
        String token = StringUtils.isNotBlank(accessToken) ? accessToken : WebUtil.getParameter("access_token");
        ApplicationAccessTokenDTO appAccessToken = StringUtils.isBlank(token)
                ? null : applicationAccessTokenApi.getByAccessToken(token);
        if (appAccessToken == null || Boolean.FALSE.equals(appAccessToken.getIsActive())) {
            return R.fail(HttpServletResponse.SC_NOT_FOUND, "application.token.invalid.or.disabled");
        }
        ApplicationVO application = applicationApi.getDtoById(appAccessToken.getApplicationId());
        boolean enableAuth = Boolean.TRUE.equals(appAccessToken.getAuthentication());
        // 无第三方登录平台，配置的登录方式为空；开启认证时补上本地登录
        List<String> configuredLoginValue = List.of();
        List<String> loginValue = enableAuth ? List.of(LOCAL_LOGIN) : configuredLoginValue;

        JSONObject customTheme = new JSONObject();
        customTheme.put(THEME_COLOR, "");
        customTheme.put(HEADER_FONT_COLOR, "");

        JSONObject meta = new JSONObject();
        meta.put("application_name", application == null ? null : application.getName());
        meta.put("application_id", appAccessToken.getApplicationId());
        meta.put("is_publish", application != null && Boolean.TRUE.equals(application.getIsPublish()));

        JSONObject result = new JSONObject();
        result.put("max_attempts", DEFAULT_MAX_ATTEMPTS);
        result.put("enable_auth", enableAuth);
        result.put("login_value", loginValue);
        result.put("configured_login_value", configuredLoginValue);
        result.put("default_value", null);
        result.put("rsa_key", systemSettingStore.getPublicKey());
        result.put("custom_theme", customTheme);
        result.put("logo", application == null ? null : application.getIcon());
        result.put("edition", Edition.IS_EE ? "EE" : "CE");
        // 社区版无授权体系，授权相关能力恒为不可用
        result.put("license_is_valid", false);
        result.put("meta", meta);
        return R.data(result);
    }

    @Hidden
    @GetMapping("/chat_user/profile")
    public R<ChatUserProfileVO> userProfile() {
        return R.data(chatApiService.chatUserProfile());
    }

    @Operation(summary = "获取应用相关信息", description = "获取应用相关信息")
    @GetMapping("/application/{appId}/profile")
    public R<ApplicationProfileVO> appProfile(@PathVariable String appId) {
        return R.data(chatApiService.appProfile(appId));
    }


}
