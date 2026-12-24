package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.dto.SystemUserGroup;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import com.maxkb4j.system.service.ISystemUserGroupService;
import com.maxkb4j.system.vo.UserSimpleVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class UserGroupController {

    private final ISystemUserGroupService userGroupService;
    private final ISystemUserGroupRelationService userGroupRelationService;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/workspace/default/user_group")
    public R<List<SystemUserGroup>> userGroup() {
        return R.data(userGroupService.grouplist());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/workspace/default/user_group")
    public R<SystemUserGroupEntity> userGroup(@RequestBody SystemUserGroupEntity systemUserGroup) {
        systemUserGroup.setWorkspaceId(AppConst.DEFAULT_ID);
        userGroupService.saveOrUpdate(systemUserGroup);
        return R.data(systemUserGroup);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @DeleteMapping("/system/workspace/default/user_group/{groupId}")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> userGroup(@PathVariable("groupId") String groupId) {
        // 先清理分组成员关联，避免删除分组时被外键约束拦截
        userGroupRelationService.lambdaUpdate()
                .eq(SystemUserGroupRelationEntity::getGroupId, groupId)
                .remove();
        return R.data(userGroupService.removeById(groupId));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/workspace/default/user_group/{groupId}/add_member")
    @Transactional
    public R<Boolean> addMember(@PathVariable("groupId") String groupId,@RequestBody List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return R.data(true);
        }
        List<String> distinctUserIds = userIds.stream().distinct().toList();
        Set<String> existingUserIds = userGroupRelationService.lambdaQuery()
                .eq(SystemUserGroupRelationEntity::getGroupId, groupId)
                .in(SystemUserGroupRelationEntity::getUserId, distinctUserIds)
                .list()
                .stream()
                .map(SystemUserGroupRelationEntity::getUserId)
                .collect(Collectors.toSet());
        List<SystemUserGroupRelationEntity> list = distinctUserIds.stream()
                .filter(userId -> !existingUserIds.contains(userId))
                .map(userId -> {
                    SystemUserGroupRelationEntity userGroupRelation = new SystemUserGroupRelationEntity();
                    userGroupRelation.setGroupId(groupId);
                    userGroupRelation.setUserId(userId);
                    return userGroupRelation;
                })
                .toList();
        if (list.isEmpty()) {
            return R.data(true);
        }
        return R.data(userGroupRelationService.saveBatch(list));
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/workspace/default/user_group/{groupId}/user_list/{current}/{size}")
    public R<IPage<UserSimpleVO>> userList(@PathVariable("groupId") String groupId, @PathVariable("current") int current, @PathVariable("size") int size, UserQuery query) {
        return R.data(userGroupService.userList(groupId,current,size,query));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/workspace/default/user_group/{groupId}/remove_member")
    public R<Boolean> removeMember(@PathVariable("groupId") String groupId,@RequestBody List<String> groupRelationIds) {
        return R.status(userGroupService.removeMember(groupId,groupRelationIds));
    }


}
