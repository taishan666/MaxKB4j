package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.constant.ResourceType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.entity.UserResourcePermissionEntity;
import com.maxkb4j.system.mapper.UserMapper;
import com.maxkb4j.system.service.IUserResourcePermissionInternalService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 权限码回归测试。
 *
 * <p>权限码由「资源权限键 + 位掩码」构成：键形如
 * {@code APPLICATION:w:<工作区>:r:<资源>}（工作区为空时省略 {@code :w:} 段），
 * 掩码是各项权限 {@code bit()} 按位或后的小写十六进制、无 {@code 0x} 前缀。
 * 授权记录里只有 VIEW 与 MANAGE 会被展开。</p>
 */
@ExtendWith(MockitoExtension.class)
class StpInterfaceImplTest {

    /** 无授权记录时仍然持有的默认工作空间权限。 */
    private static final List<String> WORKSPACE_DEFAULTS = List.of(
            "APPLICATION:w:default:r:default:fffffffffff",
            "KNOWLEDGE:w:default:r:default:fffffffffff",
            "TOOL:w:default:r:default:fffffffffff");

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, UserEntity.class);
    }

    @Mock
    private UserMapper userMapper;

    @Mock
    private IUserResourcePermissionInternalService userResourcePermissionService;

    @InjectMocks
    private StpInterfaceImpl stpInterface;

    private void activeUser() {
        UserEntity user = new UserEntity();
        user.setId("user-1");
        user.setRole(RoleConst.USER);
        user.setIsActive(true);
        when(userMapper.selectOne(any())).thenReturn(user);
    }

    private static UserResourcePermissionEntity grant(String targetId, String workspaceId, String... permissions) {
        UserResourcePermissionEntity grant = new UserResourcePermissionEntity();
        grant.setAuthTargetType(ResourceType.APPLICATION);
        grant.setTargetId(targetId);
        grant.setWorkspaceId(workspaceId);
        grant.setPermissionList(List.of(permissions));
        return grant;
    }

    /**
     * 取出绑定到指定资源的权限码，返回「资源键 → 位掩码」。
     */
    private static Map<String, Long> boundTo(List<String> permissions, String targetId) {
        Map<String, Long> bound = new LinkedHashMap<>();
        for (String permission : permissions) {
            int split = permission.lastIndexOf(':');
            String key = permission.substring(0, split);
            if (key.endsWith(":r:" + targetId)) {
                bound.put(key, Long.parseLong(permission.substring(split + 1), 16));
            }
        }
        return bound;
    }

    @Test
    void getRoleList_inactiveUser_returnsEmpty() {
        when(userMapper.selectOne(any())).thenReturn(null);

        assertThat(stpInterface.getRoleList("user-1", "ADMIN")).isEmpty();

        ArgumentCaptor<LambdaQueryWrapper<UserEntity>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(userMapper).selectOne(wrapperCaptor.capture());
        assertThat(wrapperCaptor.getValue().getSqlSegment()).contains("is_active");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs()).containsValue(true);
    }

    @Test
    void getPermissionList_inactiveUser_returnsEmptyWithoutLoadingPermissions() {
        when(userMapper.selectOne(any())).thenReturn(null);

        assertThat(stpInterface.getPermissionList("user-1", "ADMIN")).isEmpty();

        verifyNoInteractions(userResourcePermissionService);
    }

    @Test
    void activeUser_withoutGrants_returnsRoleAndWorkspaceDefaults() {
        activeUser();
        when(userResourcePermissionService.getByUserId("user-1")).thenReturn(List.of());

        assertThat(stpInterface.getRoleList("user-1", "ADMIN")).containsExactly(RoleConst.USER);
        assertThat(stpInterface.getPermissionList("user-1", "ADMIN"))
                .containsExactlyInAnyOrderElementsOf(WORKSPACE_DEFAULTS);
    }

    @Test
    void viewGrant_producesResourceBoundPermissionWithNonZeroMask() {
        activeUser();
        when(userResourcePermissionService.getByUserId("user-1"))
                .thenReturn(List.of(grant("app-1", null, Permission.VIEW)));

        List<String> permissions = stpInterface.getPermissionList("user-1", "ADMIN");

        assertThat(permissions).containsAll(WORKSPACE_DEFAULTS);
        Map<String, Long> bound = boundTo(permissions, "app-1");
        assertThat(bound).as("应生成绑定到 app-1 的资源权限码").isNotEmpty();
        assertThat(bound.keySet()).allMatch(key -> key.startsWith("APPLICATION"));
        assertThat(bound.values()).allMatch(mask -> mask != 0L);
    }

    @Test
    void workspaceIdIsPartOfTheResourceKey() {
        activeUser();
        when(userResourcePermissionService.getByUserId("user-1"))
                .thenReturn(List.of(grant("app-1", "ws-9", Permission.VIEW)));

        Map<String, Long> bound = boundTo(stpInterface.getPermissionList("user-1", "ADMIN"), "app-1");

        assertThat(bound.keySet()).allMatch(key -> key.startsWith("APPLICATION:w:ws-9:r:app-1"));
    }

    @Test
    void view与MANAGE授权展开为不同的权限位集合() {
        activeUser();
        when(userResourcePermissionService.getByUserId("user-1"))
                .thenReturn(List.of(grant("app-1", null, Permission.VIEW)));
        long viewMask = boundTo(stpInterface.getPermissionList("user-1", "ADMIN"), "app-1")
                .values().iterator().next();

        activeUser();
        when(userResourcePermissionService.getByUserId("user-1"))
                .thenReturn(List.of(grant("app-1", null, Permission.MANAGE)));
        long manageMask = boundTo(stpInterface.getPermissionList("user-1", "ADMIN"), "app-1")
                .values().iterator().next();

        assertThat(viewMask).isNotZero();
        assertThat(manageMask).isNotZero();
        assertThat(manageMask).isNotEqualTo(viewMask);
    }

    @Test
    void 非VIEW与MANAGE的授权值不展开() {
        activeUser();
        when(userResourcePermissionService.getByUserId("user-1"))
                .thenReturn(List.of(grant("app-1", null, "UNKNOWN")));

        assertThat(stpInterface.getPermissionList("user-1", "ADMIN"))
                .containsExactlyInAnyOrderElementsOf(WORKSPACE_DEFAULTS);
    }

    @Test
    void 空授权列表的记录被跳过() {
        activeUser();
        UserResourcePermissionEntity empty = new UserResourcePermissionEntity();
        empty.setAuthTargetType(ResourceType.APPLICATION);
        empty.setTargetId("app-1");
        when(userResourcePermissionService.getByUserId("user-1")).thenReturn(List.of(empty));

        assertThat(stpInterface.getPermissionList("user-1", "ADMIN"))
                .containsExactlyInAnyOrderElementsOf(WORKSPACE_DEFAULTS);
    }
}
