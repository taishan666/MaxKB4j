package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.service.IUserGroupResourcePermissionService;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

}