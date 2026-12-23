package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.entity.ChatUserGroupRelationEntity;
import com.maxkb4j.system.entity.ResourceChatUserAuthorizeEntity;
import com.maxkb4j.system.entity.ResourceChatUserGroupAuthorizeEntity;
import com.maxkb4j.system.mapper.ResourceChatUserAuthorizeMapper;
import com.maxkb4j.system.mapper.ResourceChatUserGroupAuthorizeMapper;
import com.maxkb4j.system.service.IChatUserAuthorizeApi;
import com.maxkb4j.system.service.IChatUserGroupRelationService;
import com.maxkb4j.system.service.IChatUserService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 对话用户资源授权实现：个人授权 + 用户组授权。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ChatUserAuthorizeServiceImpl implements IChatUserAuthorizeApi {

    private final IChatUserService chatUserService;
    private final IChatUserGroupRelationService chatUserGroupRelationService;
    private final ResourceChatUserAuthorizeMapper resourceChatUserAuthorizeMapper;
    private final ResourceChatUserGroupAuthorizeMapper resourceChatUserGroupAuthorizeMapper;

    @Override
    public boolean existsChatUser(String userId) {
        if (StringUtils.isBlank(userId)) {
            return false;
        }
        return chatUserService.lambdaQuery()
                .select(ChatUserEntity::getId)
                .eq(ChatUserEntity::getId, userId)
                .count() > 0;
    }

    @Override
    public Set<String> listAuthorizedResourceIds(String userId, String resourceType) {
        if (StringUtils.isBlank(userId) || StringUtils.isBlank(resourceType)) {
            return Set.of();
        }
        Set<String> resourceIds = new LinkedHashSet<>();
        // 个人直接授权
        resourceChatUserAuthorizeMapper.selectList(Wrappers.<ResourceChatUserAuthorizeEntity>lambdaQuery()
                        .select(ResourceChatUserAuthorizeEntity::getResourceId)
                        .eq(ResourceChatUserAuthorizeEntity::getResourceType, resourceType)
                        .eq(ResourceChatUserAuthorizeEntity::getUserId, userId)
                        .eq(ResourceChatUserAuthorizeEntity::getIsAuth, true))
                .stream()
                .map(ResourceChatUserAuthorizeEntity::getResourceId)
                .filter(StringUtils::isNotBlank)
                .forEach(resourceIds::add);

        // 所在用户组授权
        List<String> groupIds = chatUserGroupRelationService.lambdaQuery()
                .select(ChatUserGroupRelationEntity::getGroupId)
                .eq(ChatUserGroupRelationEntity::getUserId, userId)
                .list()
                .stream()
                .map(ChatUserGroupRelationEntity::getGroupId)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (!groupIds.isEmpty()) {
            resourceChatUserGroupAuthorizeMapper.selectList(Wrappers.<ResourceChatUserGroupAuthorizeEntity>lambdaQuery()
                            .select(ResourceChatUserGroupAuthorizeEntity::getResourceId)
                            .eq(ResourceChatUserGroupAuthorizeEntity::getResourceType, resourceType)
                            .eq(ResourceChatUserGroupAuthorizeEntity::getIsAuth, true)
                            .in(ResourceChatUserGroupAuthorizeEntity::getUserGroupId, groupIds))
                    .stream()
                    .map(ResourceChatUserGroupAuthorizeEntity::getResourceId)
                    .filter(StringUtils::isNotBlank)
                    .forEach(resourceIds::add);
        }
        return resourceIds;
    }
}
