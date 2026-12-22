package com.maxkb4j.system.service.impl;

import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.core.support.permission.DataPermissionScope;
import com.maxkb4j.core.support.permission.IDataPermissionScopeResolver;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import com.maxkb4j.user.service.IUserApi;
import com.maxkb4j.user.service.IUserGroupResourcePermissionApi;
import com.maxkb4j.user.service.IUserResourcePermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据权限范围解析器的默认实现。
 *
 * <ul>
 *   <li>无角色：无可见资源；</li>
 *   <li>ADMIN：不附加任何过滤；</li>
 *   <li>其余角色：仅可见已授权 targetIds，无授权则无可见资源。</li>
 * </ul>
 *
 * @author tarzan
 */
@Component
@RequiredArgsConstructor
public class DataPermissionScopeResolver implements IDataPermissionScopeResolver {

    private final UserContext userContext;
    private final IUserApi userApi;
    private final IUserResourcePermissionApi userResourcePermApi;
    private final IUserGroupResourcePermissionApi userGroupResourcePermApi;
    private final ISystemUserGroupRelationService userGroupRelationService;

    @Override
    public DataPermissionScope resolve(String authTargetType) {
        return resolve(authTargetType, Permission.VIEW);
    }

    @Override
    public DataPermissionScope resolveManageScope(String authTargetType) {
        return resolve(authTargetType, Permission.MANAGE);
    }

    /**
     * 按权限级别解析数据权限范围：VIEW 用于可见性过滤，MANAGE 用于删除等写操作校验。
     */
    private DataPermissionScope resolve(String authTargetType, String permission) {
        String userId = userContext.getUserId();
        Set<String> roles = userApi.getRoleById(userId);
        if (CollectionUtils.isEmpty(roles)) {
            return DataPermissionScope.empty();
        }
        if (roles.contains(RoleConst.ADMIN)) {
            return DataPermissionScope.admin();
        }
        List<String> userResourceIds = userResourcePermApi.getTargetIds(authTargetType, userId, permission);
        List<SystemUserGroupRelationEntity> userGroupRelations=userGroupRelationService.lambdaQuery().select(SystemUserGroupRelationEntity::getGroupId).eq(SystemUserGroupRelationEntity::getUserId,userId).list();
        List<String> groupIds=userGroupRelations.stream().map(SystemUserGroupRelationEntity::getGroupId).toList();
        List<String> userGroupResourceIds = userGroupResourcePermApi.getTargetIds(authTargetType, groupIds, permission);
        Set<String> resourceIds = new LinkedHashSet<>();
        if (!CollectionUtils.isEmpty(userResourceIds)) {
            resourceIds.addAll(userResourceIds);
        }
        if (!CollectionUtils.isEmpty(userGroupResourceIds)) {
            resourceIds.addAll(userGroupResourceIds);
        }
        return resourceIds.isEmpty() ? DataPermissionScope.empty() : DataPermissionScope.limited(new ArrayList<>(resourceIds));
    }
}
