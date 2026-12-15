package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.ChatUserGroupEntity;
import com.maxkb4j.system.mapper.ChatUserGroupMapper;
import com.maxkb4j.system.service.IChatUserGroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatUserGroupServiceImpl extends ServiceImpl<ChatUserGroupMapper, ChatUserGroupEntity> implements IChatUserGroupService {
}
