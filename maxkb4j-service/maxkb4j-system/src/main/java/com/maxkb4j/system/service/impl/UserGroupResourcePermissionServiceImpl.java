package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.core.support.IResourcePermissionProvider;
import com.maxkb4j.core.support.ResourcePermissionQuerySupport;
import com.maxkb4j.core.support.vo.UserGroupResourceAuthVO;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.dto.UserGroupResourceAuthDTO;
import com.maxkb4j.system.dto.UserResourceAuthDTO;
import com.maxkb4j.system.entity.*;
import com.maxkb4j.system.mapper.ResourceChatUserAuthorizeMapper;
import com.maxkb4j.system.mapper.ResourceChatUserGroupAuthorizeMapper;
import com.maxkb4j.system.mapper.UserGroupResourcePermissionMapper;
import com.maxkb4j.system.service.IChatUserGroupRelationService;
import com.maxkb4j.system.service.IChatUserGroupService;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import com.maxkb4j.system.service.ISystemUserGroupService;
import com.maxkb4j.system.service.IUserGroupResourcePermissionService;
import com.maxkb4j.system.util.PermissionDef;
import com.maxkb4j.system.util.PermissionDefUtil;
import com.maxkb4j.system.vo.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserGroupResourcePermissionServiceImpl extends ServiceImpl<UserGroupResourcePermissionMapper, UserGroupResourcePermissionEntity> implements IUserGroupResourcePermissionService {

    private final List<IResourcePermissionProvider> resourcePermissionProviders;
    private final IChatUserGroupService userGroupService;
    private final ISystemUserGroupService systemUserGroupService;
    private final ISystemUserGroupRelationService systemUserGroupRelationService;
    private final IChatUserGroupRelationService userGroupRelationService;
    private final IChatUserService userService;
    private final ResourceChatUserAuthorizeMapper resourceChatUserAuthorizeMapper;
    private final ResourceChatUserGroupAuthorizeMapper resourceChatUserGroupAuthorizeMapper;

    @Override
    public List<UserResourcePermissionVO> userGroupResourcePermissionList(String groupId, String type, String name, String[] permissions) {
        Map<String, String> permissionMap = resolveUserGroupPermissionMap(groupId, type);
        Set<String> permissionFilter = permissions == null ? Set.of() : Arrays.stream(permissions).collect(Collectors.toSet());
        return new ArrayList<>(resourcePermissionProviders.stream()
                .filter(provider -> provider.supportType().equals(type))
                .findFirst()
                .map(provider -> provider.listResource(name, permissionMap, permissionFilter))
                .orElseGet(List::of)
                .stream()
                .toList());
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

    @Override
    public IPage<ResourceUserGroupPermissionVO> resourceUserGroupPermissionPage(String resourceId, String type, int current, int size, String name, String[] permissions) {
        Set<String> permissionFilter = permissions == null ? Set.of() : Arrays.stream(permissions).collect(Collectors.toSet());
        LambdaQueryWrapper<SystemUserGroupEntity> groupWrapper = Wrappers.<SystemUserGroupEntity>lambdaQuery()
                .select(SystemUserGroupEntity::getId, SystemUserGroupEntity::getName)
                .eq(SystemUserGroupEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                .like(StringUtils.isNotBlank(name), SystemUserGroupEntity::getName, name)
                .orderByAsc(SystemUserGroupEntity::getCreateTime);
        // 无权限过滤时 VO 仅需本页用户组的权限，先分页再按本页 ID 批量加载，避免全量拉取该资源的所有权限记录
        if (permissionFilter.isEmpty()) {
            Page<SystemUserGroupEntity> groupPage = systemUserGroupService.page(new Page<>(current, size), groupWrapper);
            List<String> pageGroupIds = groupPage.getRecords().stream().map(SystemUserGroupEntity::getId).toList();
            Map<String, String> pagePermissionMap = resolveResourcePermissionMap(resourceId, type, pageGroupIds);
            Map<String, Integer> pageUserCountMap = resolveGroupUserCountMap(pageGroupIds);
            return BeanUtil.copyPage(groupPage, e -> buildUserGroupPermissionVO(e, pagePermissionMap, pageUserCountMap));
        }
        // 有权限过滤时需全量权限记录计算 include/exclude ID 集合
        Map<String, String> permissionMap = resolveResourcePermissionMap(resourceId, type, null);
        ResourcePermissionQuerySupport.PermissionIdFilter filter = ResourcePermissionQuerySupport.buildPermissionIdFilter(permissionMap, permissionFilter);
        if (filter.emptyResult()) {
            return new Page<>(current, size, 0);
        }
        if (CollectionUtils.isNotEmpty(filter.includeIds())) {
            groupWrapper.in(SystemUserGroupEntity::getId, filter.includeIds());
        }
        if (CollectionUtils.isNotEmpty(filter.excludeIds())) {
            groupWrapper.notIn(SystemUserGroupEntity::getId, filter.excludeIds());
        }
        Page<SystemUserGroupEntity> groupPage = systemUserGroupService.page(new Page<>(current, size), groupWrapper);
        Map<String, Integer> userCountMap = resolveGroupUserCountMap(groupPage.getRecords().stream().map(SystemUserGroupEntity::getId).toList());
        return BeanUtil.copyPage(groupPage, e -> buildUserGroupPermissionVO(e, permissionMap, userCountMap));
    }

    /**
     * 统计给定用户组下的用户数量，groupIds 为空时返回空映射。
     */
    private Map<String, Integer> resolveGroupUserCountMap(List<String> groupIds) {
        if (CollectionUtils.isEmpty(groupIds)) {
            return Map.of();
        }
        return systemUserGroupRelationService.lambdaQuery()
                .select(SystemUserGroupRelationEntity::getGroupId, SystemUserGroupRelationEntity::getUserId)
                .in(SystemUserGroupRelationEntity::getGroupId, groupIds)
                .list()
                .stream()
                .collect(Collectors.groupingBy(SystemUserGroupRelationEntity::getGroupId,
                        Collectors.collectingAndThen(
                                Collectors.mapping(SystemUserGroupRelationEntity::getUserId, Collectors.toSet()),
                                Set::size)));
    }

    /**
     * 加载指定资源下给定用户组的权限映射，groupIds 为空集合时返回空映射，为 null 时加载全部。
     */
    private Map<String, String> resolveResourcePermissionMap(String resourceId, String type, List<String> groupIds) {
        if (groupIds != null && groupIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<UserGroupResourcePermissionEntity> wrapper = Wrappers.<UserGroupResourcePermissionEntity>lambdaQuery()
                .select(UserGroupResourcePermissionEntity::getUserGroupId,
                        UserGroupResourcePermissionEntity::getAuthType,
                        UserGroupResourcePermissionEntity::getPermissionList)
                .eq(UserGroupResourcePermissionEntity::getTargetId, resourceId)
                .eq(UserGroupResourcePermissionEntity::getAuthTargetType, type)
                .eq(UserGroupResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID);
        if (CollectionUtils.isNotEmpty(groupIds)) {
            wrapper.in(UserGroupResourcePermissionEntity::getUserGroupId, groupIds);
        }
        return this.list(wrapper).stream()
                .collect(Collectors.toMap(UserGroupResourcePermissionEntity::getUserGroupId,
                        entity -> PermissionDefUtil.findKey(entity.getAuthType(), entity.getPermissionList()),
                        (first, second) -> first));
    }

    private ResourceUserGroupPermissionVO buildUserGroupPermissionVO(SystemUserGroupEntity entity,Map<String, String> permissionMap, Map<String, Integer> userCountMap) {
        ResourceUserGroupPermissionVO vo = new ResourceUserGroupPermissionVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setCount(userCountMap.getOrDefault(entity.getId(), 0));
        vo.setPermission(permissionMap.getOrDefault(entity.getId(), Permission.NOT_AUTH));
        return vo;
    }

    @Override
    public List<UserGroupResourceAuthVO> resourceUserGroup(String resourceType, String resourceId) {
        List<ChatUserGroupEntity> groups = userGroupService.lambdaQuery()
                .select(ChatUserGroupEntity::getId, ChatUserGroupEntity::getName)
                .list();
        if (groups.isEmpty()) {
            return List.of();
        }
        List<String> groupIds = groups.stream().map(ChatUserGroupEntity::getId).toList();
        Set<String> authorizedGroupIds = resourceChatUserGroupAuthorizeMapper.selectList(
                        Wrappers.<ResourceChatUserGroupAuthorizeEntity>lambdaQuery()
                                .select(ResourceChatUserGroupAuthorizeEntity::getUserGroupId)
                                .eq(ResourceChatUserGroupAuthorizeEntity::getResourceType, resourceType)
                                .eq(ResourceChatUserGroupAuthorizeEntity::getResourceId, resourceId)
                                .eq(ResourceChatUserGroupAuthorizeEntity::getIsAuth, true)
                                .in(ResourceChatUserGroupAuthorizeEntity::getUserGroupId, groupIds))
                .stream()
                .map(ResourceChatUserGroupAuthorizeEntity::getUserGroupId)
                .collect(Collectors.toSet());

        // 按用户组一次性聚合授权用户数，避免逐组 count 造成 N+1 查询
        Map<String, Integer> authorizedCountMap = resourceChatUserAuthorizeMapper
                .selectAuthCountByGroup(resourceType, resourceId, groupIds)
                .stream()
                .collect(Collectors.toMap(UserGroupAuthCountVO::getUserGroupId,
                        UserGroupAuthCountVO::getAuthorizedCount, (first, second) -> first));

        return groups.stream().map(group -> {
            UserGroupResourceAuthVO vo = new UserGroupResourceAuthVO();
            vo.setId(group.getId());
            vo.setName(group.getName());
            vo.setIsAuth(authorizedGroupIds.contains(group.getId()));
            vo.setAuthorizedCount(authorizedCountMap.getOrDefault(group.getId(), 0));
            return vo;
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resourceUserGroup(String resourceType, String resourceId, List<UserGroupResourceAuthDTO> list) {
        List<UserGroupResourceAuthDTO> targets = list == null ? List.of() : list.stream()
                .filter(dto -> StringUtils.isNotBlank(dto.getUserGroupId()))
                .toList();
        if (targets.isEmpty()) {
            return true;
        }

        resourceChatUserGroupAuthorizeMapper.delete(Wrappers.<ResourceChatUserGroupAuthorizeEntity>lambdaQuery()
                .eq(ResourceChatUserGroupAuthorizeEntity::getResourceType, resourceType)
                .eq(ResourceChatUserGroupAuthorizeEntity::getResourceId, resourceId)
                .in(ResourceChatUserGroupAuthorizeEntity::getUserGroupId,
                        targets.stream().map(UserGroupResourceAuthDTO::getUserGroupId).toList()));

        List<ResourceChatUserGroupAuthorizeEntity> entities = targets.stream().map(dto -> {
            ResourceChatUserGroupAuthorizeEntity entity = new ResourceChatUserGroupAuthorizeEntity();
            entity.setId(UUID.randomUUID().toString());
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            entity.setResourceId(resourceId);
            entity.setResourceType(resourceType);
            entity.setIsAuth(Boolean.TRUE.equals(dto.getIsAuth()));
            entity.setUserGroupId(dto.getUserGroupId());
            return entity;
        }).toList();
        return resourceChatUserGroupAuthorizeMapper.insertBatch(entities) > 0;
    }

    @Override
    public IPage<ResourceUserGroupUserAuthVO> resourceUserGroupMembers(String resourceType, String resourceId, String groupId, int current, int size, String username, String nickname) {
        List<String> memberIds = userGroupRelationService.lambdaQuery()
                .select(ChatUserGroupRelationEntity::getUserId)
                .eq(ChatUserGroupRelationEntity::getGroupId, groupId)
                .list()
                .stream()
                .map(ChatUserGroupRelationEntity::getUserId)
                .distinct()
                .toList();
        if (memberIds.isEmpty()) {
            return new Page<>(current, size);
        }

        Page<ChatUserEntity> userPage = userService.page(new Page<>(current, size),
                Wrappers.<ChatUserEntity>lambdaQuery()
                        .select(ChatUserEntity::getId, ChatUserEntity::getUsername, ChatUserEntity::getNickname,
                                ChatUserEntity::getSource, ChatUserEntity::getIsActive, ChatUserEntity::getCreateTime)
                        .in(ChatUserEntity::getId, memberIds)
                        .like(StringUtils.isNotBlank(username), ChatUserEntity::getUsername, username)
                        .like(StringUtils.isNotBlank(nickname), ChatUserEntity::getNickname, nickname)
                        .orderByAsc(ChatUserEntity::getCreateTime));

        List<String> pageUserIds = userPage.getRecords().stream().map(ChatUserEntity::getId).toList();
        Set<String> authorizedUserIds = pageUserIds.isEmpty() ? Set.of()
                : resourceChatUserAuthorizeMapper.selectList(Wrappers.<ResourceChatUserAuthorizeEntity>lambdaQuery()
                                .select(ResourceChatUserAuthorizeEntity::getUserId)
                                .eq(ResourceChatUserAuthorizeEntity::getResourceType, resourceType)
                                .eq(ResourceChatUserAuthorizeEntity::getResourceId, resourceId)
                                .eq(ResourceChatUserAuthorizeEntity::getUserGroupId, groupId)
                                .eq(ResourceChatUserAuthorizeEntity::getIsAuth, true)
                                .in(ResourceChatUserAuthorizeEntity::getUserId, pageUserIds))
                        .stream()
                        .map(ResourceChatUserAuthorizeEntity::getUserId)
                        .collect(Collectors.toSet());

        return BeanUtil.copyPage(userPage, user -> {
            ResourceUserGroupUserAuthVO vo = BeanUtil.copy(user, ResourceUserGroupUserAuthVO.class);
            vo.setIsAuth(authorizedUserIds.contains(user.getId()));
            return vo;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resourceUserGroupMembers(String resourceType, String resourceId, String groupId, List<UserResourceAuthDTO> list) {
        List<UserResourceAuthDTO> targets = list == null ? List.of() : list.stream()
                .filter(dto -> StringUtils.isNotBlank(dto.getChatUserId()))
                .toList();
        if (targets.isEmpty()) {
            return true;
        }

        resourceChatUserAuthorizeMapper.delete(Wrappers.<ResourceChatUserAuthorizeEntity>lambdaQuery()
                .eq(ResourceChatUserAuthorizeEntity::getResourceType, resourceType)
                .eq(ResourceChatUserAuthorizeEntity::getResourceId, resourceId)
                .eq(ResourceChatUserAuthorizeEntity::getUserGroupId, groupId)
                .in(ResourceChatUserAuthorizeEntity::getUserId,
                        targets.stream().map(UserResourceAuthDTO::getChatUserId).toList()));

        List<ResourceChatUserAuthorizeEntity> entities = targets.stream().map(dto -> {
            ResourceChatUserAuthorizeEntity entity = new ResourceChatUserAuthorizeEntity();
            entity.setId(UUID.randomUUID().toString());
            entity.setWorkspaceId(AppConst.DEFAULT_ID);
            entity.setResourceId(resourceId);
            entity.setResourceType(resourceType);
            entity.setIsAuth(Boolean.TRUE.equals(dto.getIsAuth()));
            entity.setUserId(dto.getChatUserId());
            entity.setUserGroupId(groupId);
            return entity;
        }).toList();
        return resourceChatUserAuthorizeMapper.insertBatch(entities) > 0;
    }

    @Override
    public List<ResourcePermissionVO> getByUserId(String userId) {
        if (StringUtils.isBlank(userId)) {
            return List.of();
        }
        List<String> groupIds = systemUserGroupRelationService.lambdaQuery()
                .select(SystemUserGroupRelationEntity::getGroupId)
                .eq(SystemUserGroupRelationEntity::getUserId, userId)
                .list()
                .stream()
                .map(SystemUserGroupRelationEntity::getGroupId)
                .distinct()
                .toList();
        if (CollectionUtils.isEmpty(groupIds)) {
            return List.of();
        }
        List<UserGroupResourcePermissionEntity> entities = this.lambdaQuery()
                .select(UserGroupResourcePermissionEntity::getWorkspaceId,
                        UserGroupResourcePermissionEntity::getAuthTargetType,
                        UserGroupResourcePermissionEntity::getTargetId,
                        UserGroupResourcePermissionEntity::getAuthType,
                        UserGroupResourcePermissionEntity::getPermissionList)
                .in(UserGroupResourcePermissionEntity::getUserGroupId, groupIds)
                .list();
        return BeanUtil.copyList(entities, ResourcePermissionVO.class);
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

    @Override
    public Set<String> getTargetIds(String authTargetType, List<String> groupIds, String permission) {
        if (CollectionUtils.isEmpty(groupIds) || StringUtils.isBlank(permission)) {
            return Set.of();
        }
        List<UserGroupResourcePermissionEntity> groupResourcePermissions = this.lambdaQuery()
                .select(UserGroupResourcePermissionEntity::getTargetId,
                        UserGroupResourcePermissionEntity::getPermissionList)
                .in(UserGroupResourcePermissionEntity::getUserGroupId, groupIds)
                .eq(UserGroupResourcePermissionEntity::getAuthTargetType, authTargetType)
                .eq(UserGroupResourcePermissionEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                .list();
        return groupResourcePermissions.stream()
                .filter(entity -> CollectionUtils.isNotEmpty(entity.getPermissionList())
                        && entity.getPermissionList().contains(permission))
                .map(UserGroupResourcePermissionEntity::getTargetId)
                .collect(Collectors.toSet());
    }

    @Override
    public Set<String> getTargetIds(String authTargetType, String userId, String permission) {
        List<SystemUserGroupRelationEntity> userGroupRelations=systemUserGroupRelationService.lambdaQuery().select(SystemUserGroupRelationEntity::getGroupId).eq(SystemUserGroupRelationEntity::getUserId,userId).list();
        List<String> groupIds=userGroupRelations.stream().map(SystemUserGroupRelationEntity::getGroupId).toList();
        return getTargetIds(authTargetType, groupIds, permission);
    }
}
