package com.maxkb4j.user.service;

import java.util.List;

public interface IUserGroupResourcePermissionApi {

    /**
     * 查询用户对指定资源类型中拥有某权限级别（如 {@code VIEW} / {@code MANAGE}）的目标资源 ID 列表。
     */
    List<String> getTargetIds(String authTargetType, List<String> groupIds, String permission);

}
