package com.maxkb4j.system.service;

import com.maxkb4j.system.dto.PortalProfile;

public interface IPortalApi {

    /**
     * 门户认证信息。
     *
     * @return 门户未初始化时返回默认配置；门户未开启公开访问时返回 {@code null}
     */
    PortalProfile profile();

    /**
     * 门户「智能体后端 API 访问」开关，对应 MaxKB 的 {@code get_portal_setting("enable_api")}。
     * <p>门户未初始化或未配置该字段时默认开启。</p>
     *
     * @return 是否开启 API 服务
     */
    boolean isEnableApi();
}
