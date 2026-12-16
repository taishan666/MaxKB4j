package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.ChatUserGroupRelationEntity;
import com.maxkb4j.system.mapper.ChatUserGroupRelationMapper;
import com.maxkb4j.system.service.IChatUserGroupRelationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@Service
@RequiredArgsConstructor
public class ChatUserGroupRelationServiceImpl extends ServiceImpl<ChatUserGroupRelationMapper, ChatUserGroupRelationEntity> implements IChatUserGroupRelationService {
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addMember(String groupId, List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return true;
        }
        List<String> distinctUserIds = userIds.stream().distinct().toList();
        Set<String> existingUserIds = this.lambdaQuery()
                .eq(ChatUserGroupRelationEntity::getGroupId, groupId)
                .in(ChatUserGroupRelationEntity::getUserId, distinctUserIds)
                .list()
                .stream()
                .map(ChatUserGroupRelationEntity::getUserId)
                .collect(Collectors.toSet());
        List<ChatUserGroupRelationEntity> relations = distinctUserIds.stream()
                .filter(userId -> !existingUserIds.contains(userId))
                .map(userId -> {
                    ChatUserGroupRelationEntity relation = new ChatUserGroupRelationEntity();
                    relation.setGroupId(groupId);
                    relation.setUserId(userId);
                    return relation;
                })
                .toList();
        if (relations.isEmpty()) {
            return true;
        }
        return this.saveBatch(relations);
    }
}
