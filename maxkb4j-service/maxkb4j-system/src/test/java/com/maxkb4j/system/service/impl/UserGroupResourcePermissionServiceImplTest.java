package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.AuthType;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.entity.UserGroupResourcePermissionEntity;
import com.maxkb4j.system.mapper.SystemUserGroupMapper;
import com.maxkb4j.system.mapper.SystemUserGroupRelationMapper;
import com.maxkb4j.system.mapper.UserGroupResourcePermissionMapper;
import com.maxkb4j.system.service.IChatUserGroupRelationService;
import com.maxkb4j.system.service.IChatUserGroupService;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import com.maxkb4j.system.service.ISystemUserGroupService;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionUpdateVO;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserGroupResourcePermissionServiceImplTest {

    private static final String TARGET = "target-1";
    private static final String GROUP_1 = "group-1";
    private static final String GROUP_2 = "group-2";

    private UserGroupResourcePermissionMapper permissionMapper;
    private SystemUserGroupMapper groupMapper;
    private SystemUserGroupRelationMapper relationMapper;
    private ISystemUserGroupService groupService;
    private ISystemUserGroupRelationService relationService;
    private UserGroupResourcePermissionServiceImpl service;
    private List<UserGroupResourcePermissionEntity> savedEntities;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        List.of(SystemUserGroupEntity.class, SystemUserGroupRelationEntity.class, UserGroupResourcePermissionEntity.class)
                .forEach(entity -> {
                    if (TableInfoHelper.getTableInfo(entity) == null) {
                        TableInfoHelper.initTableInfo(assistant, entity);
                    }
                });
    }

    @BeforeEach
    void setUp() {
        permissionMapper = mock(UserGroupResourcePermissionMapper.class);
        groupMapper = mock(SystemUserGroupMapper.class);
        relationMapper = mock(SystemUserGroupRelationMapper.class);
        groupService = mock(ISystemUserGroupService.class);
        relationService = mock(ISystemUserGroupRelationService.class);
        service = new UserGroupResourcePermissionServiceImpl(
                List.of(),
                mock(IChatUserGroupService.class),
                groupService,
                relationService,
                mock(IChatUserGroupRelationService.class),
                mock(IChatUserService.class),
                mock(com.maxkb4j.system.mapper.ResourceChatUserAuthorizeMapper.class),
                mock(com.maxkb4j.system.mapper.ResourceChatUserGroupAuthorizeMapper.class)) {
            @Override
            public boolean saveBatch(Collection<UserGroupResourcePermissionEntity> entityList) {
                savedEntities = new ArrayList<>(entityList);
                return true;
            }
        };
        ReflectionTestUtils.setField(service, "baseMapper", permissionMapper);
        ReflectionTestUtils.setField(service, "entityClass", UserGroupResourcePermissionEntity.class);
        when(groupService.lambdaQuery()).thenReturn(new LambdaQueryChainWrapper<>(groupMapper));
        when(relationService.lambdaQuery()).thenReturn(new LambdaQueryChainWrapper<>(relationMapper));
    }

    @Test
    void list_returnsGroupsWithPermissionAndCount() {
        when(groupService.list(any(Wrapper.class))).thenReturn(List.of(group(GROUP_1), group(GROUP_2)));
        when(permissionMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(permission(GROUP_1, AuthType.RESOURCE_PERMISSION_GROUP, List.of(Permission.MANAGE, Permission.VIEW))));
        when(relationMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(relation(GROUP_1, "u1"), relation(GROUP_1, "u2")));

        List<ResourceUserGroupPermissionVO> result = service.resourceUserGroupPermissionList(TARGET, "KNOWLEDGE_FOLDER", null, null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(GROUP_1);
        assertThat(result.get(0).getPermission()).isEqualTo(Permission.MANAGE);
        assertThat(result.get(0).getCount()).isEqualTo(2);
        assertThat(result.get(1).getId()).isEqualTo(GROUP_2);
        assertThat(result.get(1).getPermission()).isEqualTo(Permission.NOT_AUTH);
        assertThat(result.get(1).getCount()).isZero();
    }

    @Test
    void list_permissionFilterExcludesAuthorizedGroups() {
        when(permissionMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(permission(GROUP_1, AuthType.RESOURCE_PERMISSION_GROUP, List.of(Permission.VIEW))));

        List<ResourceUserGroupPermissionVO> result = service.resourceUserGroupPermissionList(TARGET, "KNOWLEDGE", null, new String[]{Permission.NOT_AUTH});

        assertThat(result).isEmpty();
    }

    @Test
    void update_replacesGroupPermissions() {
        when(groupMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        when(permissionMapper.delete(any(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class))).thenReturn(2);

        ResourceUserGroupPermissionUpdateVO vo1 = updateVO(GROUP_1, Permission.MANAGE);
        ResourceUserGroupPermissionUpdateVO vo2 = updateVO(GROUP_2, Permission.ROLE);
        boolean result = service.resourceUserGroupPermissionUpdate(TARGET, "KNOWLEDGE_FOLDER", List.of(vo1, vo2));

        assertThat(result).isTrue();
        verify(permissionMapper).delete(any(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class));
        List<UserGroupResourcePermissionEntity> saved = savedEntities;
        assertThat(saved).hasSize(2);
        assertThat(saved).allSatisfy(entity -> {
            assertThat(entity.getTargetId()).isEqualTo(TARGET);
            assertThat(entity.getAuthTargetType()).isEqualTo("KNOWLEDGE");
            assertThat(entity.getWorkspaceId()).isEqualTo(AppConst.DEFAULT_ID);
        });
        assertThat(saved.get(0).getAuthType()).isEqualTo(AuthType.RESOURCE_PERMISSION_GROUP);
        assertThat(saved.get(0).getPermissionList()).containsExactlyInAnyOrder(Permission.MANAGE, Permission.VIEW);
        assertThat(saved.get(1).getAuthType()).isEqualTo(AuthType.ROLE);
        assertThat(saved.get(1).getPermissionList()).containsExactly(Permission.ROLE);
    }

    @Test
    void update_unknownGroup_throws() {
        when(groupMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

        assertThatThrownBy(() -> service.resourceUserGroupPermissionUpdate(TARGET, "KNOWLEDGE",
                List.of(updateVO(GROUP_1, Permission.VIEW), updateVO("not-exist", Permission.VIEW))))
                .isInstanceOf(ApiException.class)
                .hasMessage("用户组不存在");
        verify(permissionMapper, never()).delete(any());
    }

    private SystemUserGroupEntity group(String id) {
        SystemUserGroupEntity entity = new SystemUserGroupEntity();
        entity.setId(id);
        entity.setName("group-" + id);
        return entity;
    }

    private UserGroupResourcePermissionEntity permission(String groupId, String authType, List<String> permissions) {
        UserGroupResourcePermissionEntity entity = new UserGroupResourcePermissionEntity();
        entity.setUserGroupId(groupId);
        entity.setAuthType(authType);
        entity.setPermissionList(permissions);
        return entity;
    }

    private SystemUserGroupRelationEntity relation(String groupId, String userId) {
        SystemUserGroupRelationEntity entity = new SystemUserGroupRelationEntity();
        entity.setGroupId(groupId);
        entity.setUserId(userId);
        return entity;
    }

    private ResourceUserGroupPermissionUpdateVO updateVO(String groupId, String permission) {
        ResourceUserGroupPermissionUpdateVO vo = new ResourceUserGroupPermissionUpdateVO();
        vo.setUserGroupId(groupId);
        vo.setPermission(permission);
        return vo;
    }
}
