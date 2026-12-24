package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.AuthType;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.core.support.IResourcePermissionProvider;
import com.maxkb4j.core.support.ResourcePermissionQuerySupport;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.entity.UserResourcePermissionEntity;
import com.maxkb4j.system.mapper.UserMapper;
import com.maxkb4j.system.mapper.UserResourcePermissionMapper;
import com.maxkb4j.system.service.IUserResourcePermissionService;
import com.maxkb4j.system.util.PermissionDef;
import com.maxkb4j.system.util.PermissionDefUtil;
import com.maxkb4j.system.vo.ResourcePermissionUpdateVO;
import com.maxkb4j.system.vo.ResourcePermissionVO;
import com.maxkb4j.system.vo.ResourceUserPermissionVO;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
public class UserResourcePermissionServiceImpl extends ServiceImpl<UserResourcePermissionMapper, UserResourcePermissionEntity> implements IUserResourcePermissionService {
    private final UserMapper userMapper;
    private final UserContext userContext;
    /**
     * 按资源类型分派的权限分页查询 SPI 集合，由各业务模块（application/knowledge/tool/model）
     * 在运行期注册实现，避免本模块反向编译依赖业务模块。
     */
    private final List<IResourcePermissionProvider> resourcePermissionProviders;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean ownerSave(String targetType, List<String> targetIds, String userId) {
        List<UserResourcePermissionEntity> entityList = targetIds.stream().map(targetId -> {
            UserResourcePermissionEntity entity = new UserResourcePermissionEntity();
            entity.setAuthTargetType(targetType);
            entity.setTargetId(targetId);
            entity.setUserId(userId);
            entity.setPermissionList(List.of(Permission.VIEW, Permission.MANAGE));
            entity.setAuthType(AuthType.RESOURCE_PERMISSION_GROUP);
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            return entity;
        }).toList();
        return this.saveBatch(entityList);
    }

    @Override
    public boolean remove(String targetType, String targetId) {
        return this.lambdaUpdate().eq(UserResourcePermissionEntity::getAuthTargetType, targetType).eq(UserResourcePermissionEntity::getTargetId, targetId).remove();
    }

    @Override
    public boolean remove(String targetType, List<String> targetIds) {
        if (CollectionUtils.isEmpty(targetIds)) {
            return false;
        }
        return this.lambdaUpdate().eq(UserResourcePermissionEntity::getAuthTargetType, targetType).in(UserResourcePermissionEntity::getTargetId, targetIds).remove();
    }

    public boolean update(String type, String targetId, String userId) {
        return this.lambdaUpdate().eq(UserResourcePermissionEntity::getAuthTargetType, type).eq(UserResourcePermissionEntity::getTargetId, targetId).eq(UserResourcePermissionEntity::getUserId, userId).update();
    }


    @Override
    public List<UserResourcePermissionVO> userResourcePermissionList(String userId, String type, String name, String[] permissions) {
        Map<String, String> permissionMap = resolveUserPermissionMap(userId, type);
        Set<String> permissionFilter = toPermissionSet(permissions);
        return resourcePermissionProviders.stream()
                .filter(provider -> provider.supportType().equals(type))
                .findFirst()
                .map(provider -> provider.listResource(name, permissionMap, permissionFilter))
                .orElseGet(List::of);
    }

    private Map<String, String> resolveUserPermissionMap(String userId, String type) {
        return resolvePermissionMap(
                Wrappers.<UserResourcePermissionEntity>lambdaQuery()
                        .eq(UserResourcePermissionEntity::getUserId, userId)
                        .eq(UserResourcePermissionEntity::getAuthTargetType, type)
                        .eq(UserResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID),
                UserResourcePermissionEntity::getTargetId);
    }

    @Override
    public List<ResourceUserPermissionVO> resourceUserPermissionList(String target, String type, String username, String nickname, String[] permissions) {
        String authTargetType = normalizeAuthTargetType(type);
        Set<String> permissionFilter = toPermissionSet(permissions);
        LambdaQueryWrapper<UserEntity> userWrapper = buildUserPermissionWrapper(nickname, username);
        // 无权限过滤时只加载返回用户的权限，避免全量拉取该资源的所有权限记录
        if (permissionFilter.isEmpty()) {
            List<UserEntity> users = userMapper.selectList(userWrapper);
            Map<String, String> permissionMap = loadResourcePermissionMap(target, authTargetType,
                    users.stream().map(UserEntity::getId).toList());
            return users.stream().map(e -> buildUserPermissionVO(e, authTargetType, permissionMap)).toList();
        }
        // 有权限过滤时需全量权限记录计算 include/exclude ID 集合
        Map<String, String> permissionMap = resolveResourcePermissionMap(target, authTargetType);
        ResourcePermissionQuerySupport.PermissionIdFilter filter = ResourcePermissionQuerySupport.buildPermissionIdFilter(permissionMap, permissionFilter);
        if (filter.emptyResult()) {
            return List.of();
        }
        applyPermissionIdFilter(userWrapper, filter);
        return userMapper.selectList(userWrapper).stream()
                .map(e -> buildUserPermissionVO(e, authTargetType, permissionMap))
                .toList();
    }

    @Override
    public IPage<ResourceUserPermissionVO> resourceUserPermissionPage(String resourceId, String type, int current, int size, String nickname, String username, String[] permissions) {
        String authTargetType = normalizeAuthTargetType(type);
        Set<String> permissionFilter = toPermissionSet(permissions);
        LambdaQueryWrapper<UserEntity> userWrapper = buildUserPermissionWrapper(nickname, username);
        // 无权限过滤时 VO 仅需本页用户的权限，先分页再按本页 ID 批量加载，避免全量拉取该资源的所有权限记录
        if (permissionFilter.isEmpty()) {
            Page<UserEntity> userPage = userMapper.selectPage(new Page<>(current, size), userWrapper);
            List<String> pageUserIds = userPage.getRecords().stream().map(UserEntity::getId).toList();
            Map<String, String> pagePermissionMap = loadResourcePermissionMap(resourceId, authTargetType, pageUserIds);
            return BeanUtil.copyPage(userPage, e -> buildUserPermissionVO(e, authTargetType, pagePermissionMap));
        }
        // 有权限过滤时需全量权限记录计算 include/exclude ID 集合
        Map<String, String> permissionMap = resolveResourcePermissionMap(resourceId, authTargetType);
        ResourcePermissionQuerySupport.PermissionIdFilter filter = ResourcePermissionQuerySupport.buildPermissionIdFilter(permissionMap, permissionFilter);
        if (filter.emptyResult()) {
            return new Page<>(current, size, 0);
        }
        applyPermissionIdFilter(userWrapper, filter);
        Page<UserEntity> userPage = userMapper.selectPage(new Page<>(current, size), userWrapper);
        return BeanUtil.copyPage(userPage, e -> buildUserPermissionVO(e, authTargetType, permissionMap));
    }

    private LambdaQueryWrapper<UserEntity> buildUserPermissionWrapper(String nickname, String username) {
        return Wrappers.<UserEntity>lambdaQuery()
                .select(UserEntity::getId, UserEntity::getNickname, UserEntity::getUsername)
                .eq(UserEntity::getIsActive, true)
                .ne(UserEntity::getId, userContext.getUserId())
                .like(StringUtils.isNotBlank(nickname), UserEntity::getNickname, nickname)
                .like(StringUtils.isNotBlank(username), UserEntity::getUsername, username)
                .orderByAsc(UserEntity::getCreateTime);
    }

    private void applyPermissionIdFilter(LambdaQueryWrapper<UserEntity> wrapper, ResourcePermissionQuerySupport.PermissionIdFilter filter) {
        if (CollectionUtils.isNotEmpty(filter.includeIds())) {
            wrapper.in(UserEntity::getId, filter.includeIds());
        }
        if (CollectionUtils.isNotEmpty(filter.excludeIds())) {
            wrapper.notIn(UserEntity::getId, filter.excludeIds());
        }
    }

    private Map<String, String> resolveResourcePermissionMap(String resourceId, String type) {
        return resolvePermissionMap(
                Wrappers.<UserResourcePermissionEntity>lambdaQuery()
                        .eq(UserResourcePermissionEntity::getTargetId, resourceId)
                        .eq(UserResourcePermissionEntity::getAuthTargetType, type)
                        .eq(UserResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID),
                UserResourcePermissionEntity::getUserId);
    }

    private String normalizeAuthTargetType(String type) {
        return type == null ? null : type.replace("_FOLDER", "");
    }

    /**
     * 加载指定资源下给定用户的权限映射，userIds 为空时返回空映射。
     */
    private Map<String, String> loadResourcePermissionMap(String resourceId, String type, List<String> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return Map.of();
        }
        return resolvePermissionMap(
                Wrappers.<UserResourcePermissionEntity>lambdaQuery()
                        .eq(UserResourcePermissionEntity::getTargetId, resourceId)
                        .eq(UserResourcePermissionEntity::getAuthTargetType, type)
                        .eq(UserResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                        .in(UserResourcePermissionEntity::getUserId, userIds),
                UserResourcePermissionEntity::getUserId);
    }

    private ResourceUserPermissionVO buildUserPermissionVO(UserEntity entity, String type, Map<String, String> permissionMap) {
        ResourceUserPermissionVO vo = new ResourceUserPermissionVO();
        vo.setId(entity.getId());
        vo.setNickname(entity.getNickname());
        vo.setUsername(entity.getUsername());
        vo.setPermission(permissionMap.getOrDefault(entity.getId(), Permission.NOT_AUTH));
        return vo;
    }


    /**
     * 加载权限记录并解析为 {@code id -> 已解析权限} 的映射，key 取自 keyGetter（目标资源 ID 或用户 ID）。
     * 同一 key 存在多条记录时保留首条。仅查询映射构建所需列。
     */
    private Map<String, String> resolvePermissionMap(LambdaQueryWrapper<UserResourcePermissionEntity> wrapper, SFunction<UserResourcePermissionEntity, String> keyGetter) {
        wrapper.select(UserResourcePermissionEntity::getUserId, UserResourcePermissionEntity::getTargetId,
                UserResourcePermissionEntity::getAuthType, UserResourcePermissionEntity::getPermissionList);
        return baseMapper.selectList(wrapper).stream()
                .collect(Collectors.toMap(keyGetter, e -> PermissionDefUtil.findKey(e.getAuthType(), e.getPermissionList()), (a, b) -> a));
    }

    private Set<String> toPermissionSet(String[] permissions) {
        return permissions == null ? Set.of() : Arrays.stream(permissions).collect(Collectors.toSet());
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean userPermissionUpdate(String userId, String resourceType, List<UserPermissionUpdateVO> list) {
        List<String> targetIds = list.stream().map(UserPermissionUpdateVO::getTargetId).toList();
        this.remove(Wrappers.<UserResourcePermissionEntity>lambdaUpdate().eq(UserResourcePermissionEntity::getUserId, userId).eq(UserResourcePermissionEntity::getAuthTargetType, resourceType).in(UserResourcePermissionEntity::getTargetId, targetIds));
        List<UserResourcePermissionEntity> saveList = list.stream().map(vo -> {
            UserResourcePermissionEntity entity = new UserResourcePermissionEntity();
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            entity.setAuthTargetType(resourceType);
            entity.setTargetId(vo.getTargetId());
            entity.setUserId(userId);
            PermissionDef permissionDef = PermissionDefUtil.get(vo.getPermission());
            entity.setAuthType(permissionDef.authType());
            entity.setPermissionList(permissionDef.permissionList());
            return entity;
        }).toList();
        return this.saveBatch(saveList);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean resourcePermissionUpdate(String resourceId, String resourceType, List<ResourcePermissionUpdateVO> list) {
        String authTargetType = normalizeAuthTargetType(resourceType);
        List<String> userIds = list.stream().map(ResourcePermissionUpdateVO::getUserId).toList();
        this.remove(Wrappers.<UserResourcePermissionEntity>lambdaUpdate().eq(UserResourcePermissionEntity::getTargetId, resourceId).eq(UserResourcePermissionEntity::getAuthTargetType, authTargetType).in(UserResourcePermissionEntity::getUserId, userIds));
        List<UserResourcePermissionEntity> saveList = list.stream().map(vo -> {
            UserResourcePermissionEntity entity = new UserResourcePermissionEntity();
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            entity.setAuthTargetType(authTargetType);
            entity.setTargetId(resourceId);
            entity.setUserId(vo.getUserId());
            PermissionDef permissionDef = PermissionDefUtil.get(vo.getPermission());
            entity.setAuthType(permissionDef.authType());
            entity.setPermissionList(permissionDef.permissionList());
            return entity;
        }).toList();
        return this.saveBatch(saveList);
    }

    @Override
    public Set<String> getTargetIds(String authTargetType, String userId, String permission) {
        List<UserResourcePermissionEntity> userResourcePermissions = this.lambdaQuery()
                .select(UserResourcePermissionEntity::getTargetId, UserResourcePermissionEntity::getPermissionList)
                .eq(UserResourcePermissionEntity::getUserId, userId)
                .eq(UserResourcePermissionEntity::getAuthTargetType, authTargetType)
                .list();
        return userResourcePermissions.stream()
                .filter(entity -> CollectionUtils.isNotEmpty(entity.getPermissionList()) && entity.getPermissionList().contains(permission))
                .map(UserResourcePermissionEntity::getTargetId)
                .collect(Collectors.toSet());
    }


    public List<ResourcePermissionVO> getByUserId(String userId) {
        List<UserResourcePermissionEntity>  list=this.lambdaQuery().eq(UserResourcePermissionEntity::getUserId, userId).list();
        return BeanUtil.copyList(list, ResourcePermissionVO.class);
    }

    @Override
    public void removeByUserIds(List<String> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return;
        }
        this.lambdaUpdate().in(UserResourcePermissionEntity::getUserId, userIds).remove();
    }

}
