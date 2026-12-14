package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.service.IUserGroupService;
import com.maxkb4j.system.vo.UserSimpleVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class UserGroupController {

    private final IUserGroupService userGroupService;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/workspace/default/user_group")
    public R<List<SystemUserGroupEntity>> userGroup() {
        return R.data(userGroupService.list());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/workspace/default/user_group")
    public R<Boolean> userGroup(@RequestBody SystemUserGroupEntity systemUserGroup) {
        systemUserGroup.setWorkspaceId(AppConst.DEFAULT_ID);
        return R.status(userGroupService.save(systemUserGroup));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/workspace/default/user_group/{groupId}/user_list/{current}/{size}")
    public R<IPage<UserSimpleVO>> userList(@PathVariable("groupId") String groupId, @PathVariable("current") int current, @PathVariable("size") int size, UserQuery dto) {
        return R.data(new IPage<>() {
            @Override
            public List<OrderItem> orders() {
                return List.of();
            }

            @Override
            public List<UserSimpleVO> getRecords() {
                return List.of();
            }

            @Override
            public IPage<UserSimpleVO> setRecords(List<UserSimpleVO> records) {
                return null;
            }

            @Override
            public long getTotal() {
                return 0;
            }

            @Override
            public IPage<UserSimpleVO> setTotal(long total) {
                return null;
            }

            @Override
            public long getSize() {
                return 0;
            }

            @Override
            public IPage<UserSimpleVO> setSize(long size) {
                return null;
            }

            @Override
            public long getCurrent() {
                return 0;
            }

            @Override
            public IPage<UserSimpleVO> setCurrent(long current) {
                return null;
            }
        });
    }


}
