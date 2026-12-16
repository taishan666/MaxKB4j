package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.system.entity.ChatUserGroupRelationEntity;

import java.util.List;

public interface IChatUserGroupRelationService extends IService<ChatUserGroupRelationEntity> {
    Boolean addMember(String groupId, List<String> userIds);
}
