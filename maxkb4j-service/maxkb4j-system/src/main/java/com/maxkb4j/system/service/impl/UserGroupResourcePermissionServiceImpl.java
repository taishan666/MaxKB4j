package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.core.support.IResourcePermissionPageProvider;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.entity.UserGroupResourcePermissionEntity;
import com.maxkb4j.system.mapper.UserGroupResourcePermissionMapper;
import com.maxkb4j.system.service.IUserGroupResourcePermissionService;
import com.maxkb4j.system.util.PermissionDef;
import com.maxkb4j.system.util.PermissionDefUtil;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserGroupResourcePermissionServiceImpl extends ServiceImpl<UserGroupResourcePermissionMapper, UserGroupResourcePermissionEntity> implements IUserGroupResourcePermissionService {

    private final List<IResourcePermissionPageProvider> resourcePermissionProviders;

    @Override
    public List<UserResourcePermissionVO> userGroupResourcePermissionList(String groupId, String type, String name, String[] permissions) {
        Map<String, String> permissionMap = resolveUserGroupPermissionMap(groupId, type);
        Set<String> permissionFilter = permissions == null ? Set.of() : Arrays.stream(permissions).collect(Collectors.toSet());
        return resourcePermissionProviders.stream()
                .filter(provider -> provider.supportType().equals(type))
                .findFirst()
                .map(provider -> provider.listResource(name, permissionMap, permissionFilter))
                .orElseGet(List::of);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean userGroupPermissionUpdate(String groupId, String type, List<UserPermissionUpdateVO> list) {
        List<String> targetIds = list.stream().map(UserPermissionUpdateVO::getTargetId).toList();
        this.remove(Wrappers.<UserGroupResourcePermissionEntity>lambdaUpdate()
                .eq(UserGroupResourcePermissionEntity::getUserGroupId, groupId)
                .eq(UserGroupResourcePermissionEntity::getAuthTargetType, type)
                .eq(UserGroupResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                .in(UserGroupResourcePermissionEntity::getTargetId, targetIds));
        List<UserGroupResourcePermissionEntity> entityList = list.stream().map(vo -> {
            UserGroupResourcePermissionEntity entity = new UserGroupResourcePermissionEntity();
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            entity.setAuthTargetType(type);
            entity.setTargetId(vo.getTargetId());
            entity.setUserGroupId(groupId);
            PermissionDef permissionDef = PermissionDefUtil.get(vo.getPermission());
            entity.setAuthType(permissionDef.authType());
            entity.setPermissionList(permissionDef.permissionList());
            return entity;
        }).toList();
        return this.saveBatch(entityList);
    }

    private Map<String, String> resolveUserGroupPermissionMap(String groupId, String type) {
        List<UserGroupResourcePermissionEntity> entities = this.lambdaQuery()
                .select(UserGroupResourcePermissionEntity::getTargetId,
                        UserGroupResourcePermissionEntity::getAuthType,
                        UserGroupResourcePermissionEntity::getPermissionList)
                .eq(UserGroupResourcePermissionEntity::getUserGroupId, groupId)
                .eq(UserGroupResourcePermissionEntity::getAuthTargetType, type)
                .eq(UserGroupResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                .list();
        return entities.stream()
                .collect(Collectors.toMap(UserGroupResourcePermissionEntity::getTargetId,
                        entity -> PermissionDefUtil.findKey(entity.getAuthType(), entity.getPermissionList()),
                        (first, second) -> first));
    }
}
