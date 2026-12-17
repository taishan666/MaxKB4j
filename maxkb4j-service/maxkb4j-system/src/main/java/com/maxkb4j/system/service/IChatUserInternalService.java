package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;

public interface IChatUserInternalService extends IChatUserService,IService<ChatUserEntity> {

    IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, UserQuery query);
    IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query);
}
