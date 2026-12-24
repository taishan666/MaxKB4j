package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.common.props.SystemProperties;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.system.dto.UserCreateDTO;
import com.maxkb4j.system.dto.UserPasswordDTO;
import com.maxkb4j.system.dto.UserUpdateDTO;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import com.maxkb4j.system.service.IUserService;
import com.maxkb4j.system.vo.UserVO;
import com.maxkb4j.user.dto.UserQuery;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class UserManageController {

    private final IUserService userService;
    private final ISystemUserGroupRelationService systemUserGroupRelationService;
    private final SystemProperties systemProperties;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/user_manage/{page}/{size}")
    public R<IPage<UserVO>> userManage(@PathVariable("page") int page, @PathVariable("size") int size, UserQuery dto) {
        Page<UserEntity> userPage = new Page<>(page, size);
        return R.data(userService.pageList(userPage, dto));
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/user_manage")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> createUser(@Valid @RequestBody UserCreateDTO dto) {
        UserEntity user = BeanUtil.copy(dto, UserEntity.class);
        boolean created = userService.createUser(user);
        if (created) {
            saveUserGroupRelations(user.getId(), dto.getUserGroupIds());
        }
        return R.status(created);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/user_manage/password")
    public R<Map<String, String>> password() {
        return R.data(Map.of("password", systemProperties.getDefaultPassword()));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/user_manage/{id}")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> updateUserById(@PathVariable("id") String id, @RequestBody UserUpdateDTO dto) {
        UserEntity user = BeanUtil.copy(dto, UserEntity.class);
        user.setId(id);
        boolean updated = userService.updateUser(user);
        if (dto.getUserGroupIds() != null) {
            // 传入分组则整体覆盖：先清理旧关联，再写入新关联
            systemUserGroupRelationService.lambdaUpdate()
                    .eq(SystemUserGroupRelationEntity::getUserId, id)
                    .remove();
            saveUserGroupRelations(id, dto.getUserGroupIds());
        }
        return R.status(updated);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @DeleteMapping("/user_manage/{id}")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> deleteUserById(@PathVariable("id") String id) {
        // 先清理分组关联，避免删除用户时被外键约束拦截
        systemUserGroupRelationService.lambdaUpdate()
                .eq(SystemUserGroupRelationEntity::getUserId, id)
                .remove();
        return R.status(userService.deleteUserById(id));
    }

    /**
     * 写入用户与用户组的关联关系（去重、忽略空值）。
     */
    private void saveUserGroupRelations(String userId, List<String> userGroupIds) {
        if (userGroupIds == null || userGroupIds.isEmpty()) {
            return;
        }
        List<SystemUserGroupRelationEntity> relations = userGroupIds.stream()
                .filter(groupId -> groupId != null && !groupId.isBlank())
                .distinct()
                .map(groupId -> {
                    SystemUserGroupRelationEntity relation = new SystemUserGroupRelationEntity();
                    relation.setUserId(userId);
                    relation.setGroupId(groupId);
                    return relation;
                })
                .toList();
        if (!relations.isEmpty()) {
            systemUserGroupRelationService.saveBatch(relations);
        }
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/user_manage/batch_delete")
    public R<Boolean> batchDelete(@Valid @RequestBody List<String> ids) {
        return R.status(userService.batchDelete(ids));
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/user_manage/{id}/re_password")
    public R<Boolean> updatePassword(@PathVariable("id") String id, @Valid @RequestBody UserPasswordDTO dto) {
        if (!dto.getPassword().equals(dto.getRePassword())) {
            return R.fail(I18nUtil.get("user.password.not.match"));
        }
        return R.status(userService.updatePassword(id, dto));
    }

}
