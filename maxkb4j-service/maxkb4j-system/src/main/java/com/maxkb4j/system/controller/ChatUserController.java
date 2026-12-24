package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.dto.ChatUserDTO;
import com.maxkb4j.system.dto.ChatUserRePasswordDTO;
import com.maxkb4j.system.dto.UserAddGroupDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.vo.ChatUserVO;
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
public class ChatUserController {


    private final IChatUserService chatUserService;


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/chat_user/list")
    public R<List<ChatUserEntity>> list(UserQuery dto) {
        return R.data(chatUserService.userList(dto));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user")
    @Transactional
    public R<Boolean> add(@RequestBody ChatUserDTO dto) {
        return R.status(chatUserService.saveUser(dto));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/system/chat_user/{id}")
    @Transactional
    public R<Boolean> update(@PathVariable String id, @RequestBody ChatUserDTO dto) {
        dto.setId(id);
        return R.status(chatUserService.updateUser(dto));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/system/chat_user/{userId}/re_password")
    public R<Boolean> resetPassword(@PathVariable String userId, @RequestBody ChatUserRePasswordDTO dto) {
        return R.status(chatUserService.rePassword(userId, dto));
    }


    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @DeleteMapping("/system/chat_user/{id}")
    public R<Boolean> delete(@PathVariable String id) {
        return R.data(chatUserService.delete(id));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user/batch_delete")
    public R<Boolean> batchDelete(@RequestBody List<String> ids) {
        return R.data(chatUserService.batchDelete(ids));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/system/chat_user/batch_add_group")
    public R<Boolean> batchAddGroup(@RequestBody UserAddGroupDTO dto) {
        return R.data(chatUserService.batchAddGroup(dto));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/system/chat_user/user_manage/{current}/{size}")
    public R<IPage<ChatUserVO>> userManage(@PathVariable("current") int current, @PathVariable("size") int size, UserQuery dto) {
        Page<ChatUserEntity> userPage = new Page<>(current, size);
        return R.data(chatUserService.pageList(userPage, dto));
    }


}
