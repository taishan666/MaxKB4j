package com.maxkb4j.system.service;

import com.maxkb4j.system.dto.PortalProfile;

public interface IPortalApi {

    /**
     * 门户认证信息。
     *
     * @return 门户未初始化时返回默认配置；门户未开启公开访问时返回 {@code null}
     */
    PortalProfile profile();
}
