package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.system.dto.SystemUserGroup;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.mapper.SystemUserGroupMapper;
import com.maxkb4j.system.mapper.SystemUserGroupRelationMapper;
import com.maxkb4j.system.mapper.UserMapper;
import com.maxkb4j.system.service.ISystemUserGroupService;
import com.maxkb4j.system.vo.UserSimpleVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@Service
@RequiredArgsConstructor
public class UserGroupServiceImpl extends ServiceImpl<SystemUserGroupMapper, SystemUserGroupEntity> implements ISystemUserGroupService {

    private final SystemUserGroupRelationMapper systemUserGroupRelationMapper;
    private final UserMapper userMapper;

    @Override
    public IPage<UserSimpleVO> userList(String groupId, int current, int size, UserQuery query) {
        List<SystemUserGroupRelationEntity> relations = systemUserGroupRelationMapper.selectList(
                Wrappers.lambdaQuery(SystemUserGroupRelationEntity.class)
                        .eq(SystemUserGroupRelationEntity::getGroupId, groupId));
        if (relations.isEmpty()) {
            return BeanUtil.copyPage(new Page<UserEntity>(current, size), UserSimpleVO.class);
        }

        Map<String, String> relationIdByUserId = relations.stream()
                .collect(Collectors.toMap(
                        SystemUserGroupRelationEntity::getUserId,
                        SystemUserGroupRelationEntity::getId,
                        (first, second) -> first));

        UserQuery userQuery = query == null ? new UserQuery() : query;
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.in(UserEntity::getId, relationIdByUserId.keySet());
        wrapper.eq(StringUtils.isNotBlank(userQuery.getId()), UserEntity::getId, userQuery.getId());
        wrapper.like(StringUtils.isNotBlank(userQuery.getUsername()), UserEntity::getUsername, userQuery.getUsername());
        wrapper.like(StringUtils.isNotBlank(userQuery.getNickname()), UserEntity::getNickname, userQuery.getNickname());
        wrapper.like(StringUtils.isNotBlank(userQuery.getEmail()), UserEntity::getEmail, userQuery.getEmail());
        wrapper.eq(userQuery.getIsActive() != null, UserEntity::getIsActive, userQuery.getIsActive());
        wrapper.eq(StringUtils.isNotBlank(userQuery.getSource()), UserEntity::getSource, userQuery.getSource());
        wrapper.orderByDesc(UserEntity::getCreateTime);

        Page<UserEntity> userPage = new Page<>(current, size);
        userMapper.selectPage(userPage, wrapper);
        return BeanUtil.copyPage(userPage, user -> {
            UserSimpleVO vo = BeanUtil.copy(user, UserSimpleVO.class);
            vo.setSystemUserGroupRelationId(relationIdByUserId.get(user.getId()));
            return vo;
        });
    }

    @Override
    public boolean removeMember(String groupId, List<String> groupRelationIds) {
        List<String> relationIds = groupRelationIds == null ? List.of() : groupRelationIds.stream()
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (!relationIds.isEmpty()) {
            return systemUserGroupRelationMapper.delete(
                    Wrappers.lambdaQuery(SystemUserGroupRelationEntity.class)
                            .eq(SystemUserGroupRelationEntity::getGroupId, groupId)
                            .in(SystemUserGroupRelationEntity::getId, relationIds)) > 0;
        }
        return true;
    }

    @Override
    public List<SystemUserGroup> grouplist() {
        List<SystemUserGroupEntity> groups = this.lambdaQuery()
                .eq(SystemUserGroupEntity::getWorkspaceId, AppConst.DEFAULT_ID)
                .list();
        if (groups.isEmpty()) {
            return List.of();
        }

        Map<String, Long> countByGroupId = systemUserGroupRelationMapper.selectList(
                        Wrappers.lambdaQuery(SystemUserGroupRelationEntity.class)
                                .in(SystemUserGroupRelationEntity::getGroupId,
                                        groups.stream().map(SystemUserGroupEntity::getId).toList()))
                .stream()
                .collect(Collectors.groupingBy(
                        SystemUserGroupRelationEntity::getGroupId,
                        Collectors.counting()));

        return BeanUtil.copyList(groups, group -> {
            SystemUserGroup dto = BeanUtil.copy(group, SystemUserGroup.class);
            dto.setCount(countByGroupId.getOrDefault(group.getId(), 0L).intValue());
            return dto;
        });
    }
}
