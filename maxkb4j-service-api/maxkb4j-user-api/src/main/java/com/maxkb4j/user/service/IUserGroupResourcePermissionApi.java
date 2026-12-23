package com.maxkb4j.user.service;

import java.util.List;
import java.util.Set;

public interface IUserGroupResourcePermissionApi {

    /**
     * 查询用户对指定资源类型中拥有某权限级别（如 {@code VIEW} / {@code MANAGE}）的目标资源 ID 列表。
     */
    Set<String> getTargetIds(String authTargetType, List<String> groupIds, String permission);

    Set<String> getTargetIds(String authTargetType, String userId, String permission);

}
