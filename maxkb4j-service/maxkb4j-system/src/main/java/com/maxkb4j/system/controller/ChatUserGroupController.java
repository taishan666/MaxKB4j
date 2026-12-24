package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.dto.AddMemberDTO;
import com.maxkb4j.system.dto.RemoveMemberDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.entity.ChatUserGroupEntity;
import com.maxkb4j.system.entity.ChatUserGroupRelationEntity;
import com.maxkb4j.system.service.IChatUserGroupRelationService;
import com.maxkb4j.system.service.IChatUserGroupService;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class ChatUserGroupController {

    private final IChatUserGroupService chatUserGroupService;
    private final IChatUserGroupRelationService chatUserGroupRelationService;
    private final IChatUserService chatUserService;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/group")
    public R<List<ChatUserGroupEntity>> group() {
        return R.data(chatUserGroupService.list());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/group")
    public R<Boolean> add(@RequestBody ChatUserGroupEntity entity) {
        return R.data(chatUserGroupService.saveOrUpdate(entity));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @DeleteMapping("/system/group/{groupId}")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> update(@PathVariable String groupId) {
        // 先清理分组成员关联(user_group_relation)，避免删除分组时被外键约束拦截
        chatUserGroupRelationService.lambdaUpdate()
                .eq(ChatUserGroupRelationEntity::getGroupId, groupId)
                .remove();
        return R.data(chatUserGroupService.removeById(groupId));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/group/{groupId}/user_list/{current}/{size}")
    public R<IPage<ChatUserSimpleVO>> groupUserList(@PathVariable String groupId, @PathVariable("current") int current, @PathVariable("size") int size, UserQuery dto) {
        Page<ChatUserEntity> userPage = new Page<>(current, size);
        return R.data(chatUserService.groupPageList(userPage,groupId,dto));
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/group/{groupId}/add_member")
    public R<Boolean> addMember(@PathVariable String groupId, @RequestBody AddMemberDTO dto) {
        return R.data(chatUserGroupRelationService.addMember(groupId,dto.getUserIds()));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/group/{groupId}/remove_member")
    public R<Boolean> removeMember(@PathVariable String groupId, @RequestBody RemoveMemberDTO dto) {
        return R.data(chatUserGroupRelationService.lambdaUpdate()
                        .eq(ChatUserGroupRelationEntity::getGroupId,groupId)
                        .in(CollectionUtils.isNotEmpty(dto.getGroupRelationIds()), ChatUserGroupRelationEntity::getId,dto.getGroupRelationIds())
                .remove());
    }



}
