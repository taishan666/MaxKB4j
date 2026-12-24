package com.maxkb4j.system.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.auth.constants.Edition;
import com.maxkb4j.common.cache.SystemKeyStore;
import com.maxkb4j.system.dto.PortalProfile;
import com.maxkb4j.system.entity.PortalEntity;
import com.maxkb4j.system.mapper.PortalMapper;
import com.maxkb4j.system.service.IPortalService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PortalServiceImpl extends ServiceImpl<PortalMapper, PortalEntity> implements IPortalService {

    /**
     * 门户未配置 Logo 时的默认图标
     */
    private static final String DEFAULT_LOGO = "./favicon.ico";

    /**
     * 本地登录方式
     */
    private static final String LOCAL_LOGIN = "LOCAL";

    /**
     * 门户默认语言
     */
    private static final String DEFAULT_LANGUAGE = "zh-CN";

    private static final String META_PORTAL_NAME = "portal_name";

    private static final String THEME_COLOR = "theme_color";

    private static final String AUTH_CONFIG_MAX_ATTEMPTS = "max_attempts";

    private static final String AUTH_CONFIG_LOGIN_VALUE = "login_value";

    private static final String AUTH_CONFIG_TYPE = "type";

    private final SystemKeyStore systemKeyStore;

    @Override
    public PortalEntity getPortalInfo() {
        return lambdaQuery().one();
    }

    @Override
    public boolean isEnableApi() {
        PortalEntity portal = getPortalInfo();
        return portal == null || portal.getEnableApi() == null || Boolean.TRUE.equals(portal.getEnableApi());
    }

    @Override
    public boolean isEnableAgentMcpService() {
        PortalEntity portal = getPortalInfo();
        return portal != null && Boolean.TRUE.equals(portal.getEnableAgentMcpService());
    }

    @Override
    public boolean isEnableKnowledgeBaseApi() {
        PortalEntity portal = getPortalInfo();
        return portal != null && Boolean.TRUE.equals(portal.getEnableKnowledgeBaseApi());
    }

    @Override
    public List<String> getCorsAllowedOrigins() {
        PortalEntity portal = getPortalInfo();
        if (portal == null || !Boolean.TRUE.equals(portal.getEnableCors())) {
            return null;
        }
        List<String> crossDomainList = portal.getCrossDomainList();
        if (crossDomainList == null) {
            return List.of();
        }
        return crossDomainList.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PortalEntity savePortalInfo(PortalEntity entity) {
        PortalEntity existing = lambdaQuery().one();
        entity.setId(existing == null ? null : existing.getId());
        saveOrUpdate(entity);
        return getPortalInfo();
    }

    @Override
    public PortalEntity updateName(String name) {
        PortalEntity existing = lambdaQuery().one();
        if (existing != null) {
            existing.setName(name);
            updateById(existing);
        }
        return existing;
    }

    /**
     * 门户认证信息，门户未初始化时返回默认配置。
     * <p>门户存在但未开启公开访问时返回 {@code null}，由调用方按 404 处理。</p>
     */
    @Override
    public PortalProfile profile() {
        PortalEntity portal = getPortalInfo();
        if (portal != null && !Boolean.TRUE.equals(portal.getEnablePublicAccess())) {
            return null;
        }
        PortalProfile profile = new PortalProfile();
        profile.setRsaKey(systemKeyStore.getPublicKey());
        profile.setEdition(Edition.IS_EE ? "EE" : "CE");
        // 社区版无授权体系，授权相关能力恒为不可用
        profile.setLicenseIsValid(false);
        profile.setLanguage(DEFAULT_LANGUAGE);
        // 主题配置为专业版能力，社区版返回空主题色
        profile.setCustomTheme(Map.of(THEME_COLOR, ""));
        if (portal == null) {
            profile.setMaxAttempts(1);
            profile.setEnableAuth(false);
            profile.setLoginValue(List.of(LOCAL_LOGIN));
            profile.setDefaultValue(LOCAL_LOGIN);
            profile.setMeta(Map.of(META_PORTAL_NAME, ""));
            profile.setLogo(DEFAULT_LOGO);
            return profile;
        }
        JSONObject authConfig = portal.getAuthConfig() == null ? new JSONObject() : portal.getAuthConfig();
        Integer maxAttempts = authConfig.getInteger(AUTH_CONFIG_MAX_ATTEMPTS);
        profile.setMaxAttempts(maxAttempts == null ? 1 : maxAttempts);
        profile.setEnableAuth(false);
        profile.setLoginValue(loginValues(authConfig));
        String type = authConfig.getString(AUTH_CONFIG_TYPE);
        profile.setDefaultValue(type == null ? LOCAL_LOGIN : type);
        profile.setMeta(Map.of(META_PORTAL_NAME, StringUtils.defaultString(portal.getName())));
        profile.setLogo(StringUtils.defaultIfBlank(portal.getLogo(), DEFAULT_LOGO));
        return profile;
    }

    /**
     * 门户认证配置中允许的登录方式，未配置时返回空列表。
     */
    private List<String> loginValues(JSONObject authConfig) {
        JSONArray loginValue = authConfig.getJSONArray(AUTH_CONFIG_LOGIN_VALUE);
        return loginValue == null ? List.of() : loginValue.toJavaList(String.class);
    }
}
