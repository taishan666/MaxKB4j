package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.dto.ChatUserDTO;
import com.maxkb4j.system.dto.UserAddGroupDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.entity.UserGroupRelationEntity;
import com.maxkb4j.system.service.IChatUserInternalService;
import com.maxkb4j.system.service.IUserGroupRelationService;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.system.constant.UserSource;
import com.maxkb4j.system.dto.PasswordDTO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class ChatUserController {


    private final IChatUserInternalService chatUserService;
    private final IUserGroupRelationService userGroupRelationService;


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/chat_user/list")
    public R<List<ChatUserEntity>> list(UserQuery dto) {
        LambdaQueryWrapper<ChatUserEntity> wrapper = Wrappers.lambdaQuery();
        if (dto.getUsername() != null && !dto.getUsername().isEmpty()) {
            wrapper.like(ChatUserEntity::getUsername, dto.getUsername());
        }
        if (dto.getNickname() != null && !dto.getNickname().isEmpty()) {
            wrapper.like(ChatUserEntity::getNickname, dto.getNickname());
        }
        if (dto.getSource() != null && !dto.getSource().isEmpty()) {
            wrapper.eq(ChatUserEntity::getSource, dto.getSource());
        }
        return R.data(chatUserService.list(wrapper));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user")
    @Transactional
    public R<Boolean> add(@RequestBody ChatUserDTO dto) {
        dto.setSource(UserSource.LOCAL);
        dto.setIsActive(true);
        chatUserService.save(dto);
        List<String> userGroupIds = dto.getUserGroupIds();
        return R.data(userGroupRelationService.saveBatch(userGroupIds.stream().map(groupId -> UserGroupRelationEntity.builder().userId(dto.getId()).groupId(groupId).build()).toList()));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/system/chat_user/{id}")
    @Transactional
    public R<Boolean> update(@PathVariable String id,@RequestBody ChatUserDTO dto) {
        dto.setId(id);
        chatUserService.updateById(dto);
        userGroupRelationService.lambdaUpdate().eq(UserGroupRelationEntity::getUserId,id).remove();
        List<String> userGroupIds = dto.getUserGroupIds();
        return R.data(userGroupRelationService.saveBatch(userGroupIds.stream().map(groupId -> UserGroupRelationEntity.builder().userId(dto.getId()).groupId(groupId).build()).toList()));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/system/chat_user/{id}/rePassword")
    @Transactional
    public R<Boolean> rePassword(@PathVariable String id,@RequestBody PasswordDTO dto) {
        if (!Objects.equals(dto.getPassword(),dto.getRePassword())){
            return R.fail("密码不一致");
        }
        ChatUserEntity entity = new ChatUserEntity();
        entity.setId(id);
        entity.setPassword(dto.getPassword());
        return R.data(chatUserService.updateById(entity));
    }



    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @DeleteMapping("/system/chat_user/{id}")
    @Transactional
    public R<Boolean> delete(@PathVariable String id) {
        chatUserService.removeById(id);
        return R.data(userGroupRelationService.lambdaUpdate().eq(UserGroupRelationEntity::getUserId,id).remove());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user/batch_delete")
    @Transactional
    public R<Boolean> batchDelete(@RequestBody List<String> ids) {
        if (ids.isEmpty()){
            return R.data(true);
        }
        chatUserService.removeByIds(ids);
        return R.data(userGroupRelationService.lambdaUpdate().in(UserGroupRelationEntity::getUserId,ids).remove());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user/batch_add_group")
    @Transactional
    public R<Boolean> batchAddGroup(@RequestBody UserAddGroupDTO dto) {
        List<String> userIds = dto.getIds();
        List<String> userGroupIds = dto.getUserGroupIds();
        if (userIds.isEmpty()||userGroupIds.isEmpty()){
            return R.data(true);
        }
        List<UserGroupRelationEntity> relations=new ArrayList<>();
        if (Boolean.FALSE.equals(dto.getIsAppend())){
            userGroupRelationService.lambdaUpdate().in(UserGroupRelationEntity::getUserId,userIds).remove();
            for (String groupId : userGroupIds) {
                for (String userId : userIds) {
                    relations.add(UserGroupRelationEntity.builder().userId(userId).groupId(groupId).build());
                }
            }
        }else {
            List<UserGroupRelationEntity> existRelations = userGroupRelationService.lambdaQuery()
                    .in(UserGroupRelationEntity::getGroupId, userGroupIds)
                    .in(UserGroupRelationEntity::getUserId, userIds)
                    .list();
            // 将已存在的 (groupId, userId) 组合存入 Set，O(1) 查找
            Set<String> existKeys = existRelations.stream()
                    .map(r -> r.getGroupId() + "_" + r.getUserId())
                    .collect(Collectors.toSet());
            for (String groupId : userGroupIds) {
                for (String userId : userIds) {
                    if (!existKeys.contains(groupId + "_" + userId)) {
                        relations.add(UserGroupRelationEntity.builder().userId(userId).groupId(groupId).build());
                    }
                }
            }
        }
        if (!relations.isEmpty()) {
            return R.data(userGroupRelationService.saveBatch(relations));
        }
        return R.data(true);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/chat_user/user_manage/{current}/{size}")
    public R<IPage<ChatUserVO>> userManage(@PathVariable("current") int current, @PathVariable("size") int size, UserQuery dto) {
        Page<ChatUserEntity> userPage = new Page<>(current, size);
        return R.data(chatUserService.pageList(userPage,dto));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/chat_user/sync_types")
    public R<JSONObject> syncTypes() {
        return R.data(new JSONObject());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user/sync/{source}")
    public R<JSONObject> sync(@PathVariable String source) {
        return R.data(new JSONObject());
    }



}
