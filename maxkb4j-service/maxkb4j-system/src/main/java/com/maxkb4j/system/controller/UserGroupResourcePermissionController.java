package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.core.support.vo.UserGroupResourceAuthVO;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.dto.UserGroupResourceAuthDTO;
import com.maxkb4j.system.dto.UserResourceAuthDTO;
import com.maxkb4j.system.service.IUserGroupResourcePermissionService;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionUpdateVO;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionVO;
import com.maxkb4j.system.vo.ResourceUserGroupUserAuthVO;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * @author tarzan
 * @date 2025-8-25 12:42:39
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class UserGroupResourcePermissionController {

    private final IUserGroupResourcePermissionService userGroupResourcePermissionService;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/user_group_resource_permission/user_group/{groupId}/resource/{type}")
    public R<List<UserResourcePermissionVO>> userGroupResourcePage(@PathVariable String groupId, @PathVariable String type, String name, String[] permission) {
        return R.data(userGroupResourcePermissionService.userGroupResourcePermissionList(groupId, type, name, permission));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/user_group_resource_permission/user_group/{groupId}/resource/{type}")
    public R<Boolean> userGroupResourcePage(@PathVariable String groupId, @PathVariable String type, @RequestBody List<UserPermissionUpdateVO> list) {
        return R.data(userGroupResourcePermissionService.userGroupPermissionUpdate(groupId, type, list));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/resource_user_group_permission/resource/{resourceId}/resource/{type}")
    public R<List<ResourceUserGroupPermissionVO>> resourceUserGroupList(@PathVariable String resourceId, @PathVariable String type, String name, String[] permission,
                                                                       @RequestParam(value = "permission[]", required = false) String[] permissionBracket) {
        return R.data(userGroupResourcePermissionService.resourceUserGroupPermissionList(resourceId, type, name, mergePermissions(permission, permissionBracket)));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/resource_user_group_permission/resource/{resourceId}/resource/{type}")
    public R<Boolean> resourceUserGroupPermissionUpdate(@PathVariable String resourceId, @PathVariable String type, @RequestBody List<ResourceUserGroupPermissionUpdateVO> list) {
        return R.status(userGroupResourcePermissionService.resourceUserGroupPermissionUpdate(resourceId, type, list));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/resource_user_group_permission/resource/{resourceId}/resource/{type}/{current}/{size}")
    public R<IPage<ResourceUserGroupPermissionVO>> resourceUserGroupPage(@PathVariable String resourceId, @PathVariable String type, @PathVariable int current, @PathVariable int size, String name, String[] permission) {
        return R.data(userGroupResourcePermissionService.resourceUserGroupPermissionPage(resourceId, type, current, size, name, permission));
    }

    private String[] mergePermissions(String[] permission, String[] permissionBracket) {
        return Stream.concat(permission == null ? Stream.empty() : Arrays.stream(permission),
                        permissionBracket == null ? Stream.empty() : Arrays.stream(permissionBracket))
                .toArray(String[]::new);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/{resourceType}/{resourceId}/user_group")
    public R<List<UserGroupResourceAuthVO>> resourceUserGroup(@PathVariable String resourceType, @PathVariable String resourceId) {
        return R.data(userGroupResourcePermissionService.resourceUserGroup(resourceType, resourceId));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/{resourceType}/{resourceId}/user_group")
    public R<Boolean> resourceUserGroup(@PathVariable String resourceType, @PathVariable String resourceId,@RequestBody List<UserGroupResourceAuthDTO> list) {
        return R.status(userGroupResourcePermissionService.resourceUserGroup(resourceType, resourceId,list));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/{resourceType}/{resourceId}/user_group_id/{groupId}/{current}/{size}")
    public R<IPage<ResourceUserGroupUserAuthVO>> resourceUserGroupMembers(@PathVariable String resourceType, @PathVariable String resourceId, @PathVariable String groupId, @PathVariable int current, @PathVariable int size, String username, String nickname) {
        return R.data(userGroupResourcePermissionService.resourceUserGroupMembers(resourceType, resourceId, groupId, current, size, username, nickname));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/{resourceType}/{resourceId}/user_group_id/{groupId}")
    public R<Boolean> resourceUserGroupMembers(@PathVariable String resourceType, @PathVariable String resourceId, @PathVariable String groupId,@RequestBody List<UserResourceAuthDTO> list) {
        return R.status(userGroupResourcePermissionService.resourceUserGroupMembers(resourceType, resourceId,groupId,list));
    }




}