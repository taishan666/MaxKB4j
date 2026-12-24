package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.service.IUserService;
import com.maxkb4j.system.service.IUserResourcePermissionService;
import com.maxkb4j.system.vo.*;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * @author tarzan
 * @date 2025-8-25 12:42:39
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class UserResourcePermissionController {

    private final IUserResourcePermissionService userResourcePermissionService;
    private final IUserService userService;

    @SaCheckRole(type= LoginType.ADMIN,value = {RoleConst.ADMIN, RoleConst.USER},mode = SaMode.OR)
    @GetMapping("/user_list")
    public R<List<UserNameVO>> userList(String nickname) {
        return R.data(userService.listActiveUserNames(nickname));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/user_member")
    public R<List<UserVO>> userMembers() {
        List<UserVO> users = BeanUtil.copyList(userService.listActiveMembers(), UserVO.class);
        users.forEach(user -> user.setRoles(Set.of(user.getRole())));
        return R.data(users);
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/user_resource_permission/user/{userId}/resource/{type}")
    public R<List<UserResourcePermissionVO>> userResourceList(@PathVariable String userId, @PathVariable String type, String name, String[] permission) {
        return R.data(userResourcePermissionService.userResourcePermissionList(userId, type, name, permission));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/resource_user_permission/resource/{resourceId}/resource/{type}")
    public R<List<ResourceUserPermissionVO>> resourceUserList(@PathVariable String resourceId, @PathVariable String type,
                                                              String nickname, @RequestParam(value = "nick_name", required = false) String nickName,
                                                              String username, String[] permission,
                                                              @RequestParam(value = "permission[]", required = false) String[] permissionBracket) {
        return R.data(userResourcePermissionService.resourceUserPermissionList(resourceId, type, username,
                StringUtils.isNotBlank(nickname) ? nickname : nickName, mergePermissions(permission, permissionBracket)));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/resource_user_permission/resource/{resourceId}/resource/{type}/{current}/{size}")
    public R<IPage<ResourceUserPermissionVO>> resourceUserPage(@PathVariable String resourceId, @PathVariable String type, @PathVariable int current, @PathVariable int size, String nickname, String username, String[] permission) {
        return R.data(userResourcePermissionService.resourceUserPermissionPage(resourceId, type, current, size, nickname, username, permission));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/resource_user_permission/resource/{resourceId}/resource/{resourceType}")
    public R<Boolean> resourcePermissionUpdate(@PathVariable String resourceId, @PathVariable String resourceType, @RequestBody List<ResourcePermissionUpdateVO> list) {
        return R.status(userResourcePermissionService.resourcePermissionUpdate(resourceId, resourceType, list));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/user_resource_permission/user/{userId}/resource/{resourceType}")
    public R<Boolean> userPermissionUpdate(@PathVariable String userId, @PathVariable String resourceType, @RequestBody List<UserPermissionUpdateVO> list) {
        return R.status(userResourcePermissionService.userPermissionUpdate(userId, resourceType, list));
    }

    private String[] mergePermissions(String[] permission, String[] permissionBracket) {
        return Stream.concat(permission == null ? Stream.empty() : Arrays.stream(permission),
                        permissionBracket == null ? Stream.empty() : Arrays.stream(permissionBracket))
                .toArray(String[]::new);
    }
}