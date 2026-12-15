package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.mapper.ChatUserMapper;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Service
@RequiredArgsConstructor
public class ChatUserServiceImpl extends ServiceImpl<ChatUserMapper, ChatUserEntity> implements IChatUserService {

    @Override
    public IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, UserQuery query) {
        return baseMapper.pageList(userPage,query);
    }

    @Override
    public IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query) {
        IPage<ChatUserSimpleVO> userVoPage= baseMapper.groupPageList(userPage,groupId,query);
        userVoPage.getRecords().forEach(vo->vo.setIsAuth(true));
        return userVoPage;
    }
}
