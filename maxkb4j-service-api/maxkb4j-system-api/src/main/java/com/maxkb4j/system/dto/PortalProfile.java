package com.maxkb4j.system.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 门户认证信息，对应 MaxKB 的 {@code PortalAuthProfileSerializer.profile()}。
 *
 * @author tarzan
 */
@Data
public class PortalProfile {

    /**
     * 登录失败锁定阈值，取门户认证配置中的 max_attempts
     */
    @JsonProperty("max_attempts")
    private Integer maxAttempts;

    /**
     * 是否开启身份认证，门户固定为 false
     */
    @JsonProperty("enable_auth")
    private Boolean enableAuth;

    /**
     * 允许的登录方式
     */
    @JsonProperty("login_value")
    private List<String> loginValue;

    /**
     * 默认登录方式，取门户认证配置中的 type
     */
    @JsonProperty("default_value")
    private String defaultValue;

    /**
     * 登录口令加密所需的 RSA 公钥
     */
    @JsonProperty("rsa_key")
    private String rsaKey;

    /**
     * 门户元信息，形如 {@code {"portal_name": "xxx"}}
     */
    private Map<String, String> meta;

    private String logo;

    private String edition;

    @JsonProperty("license_is_valid")
    private Boolean licenseIsValid;

    private String language;

    /**
     * 门户主题配置，形如 {@code {"theme_color": ""}}
     */
    @JsonProperty("custom_theme")
    private Map<String, String> customTheme;
}
