package com.maxkb4j.system.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.system.dto.ChatUserGroup;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.mapper.ChatUserMapper;
import com.maxkb4j.system.service.IChatUserGroupService;
import com.maxkb4j.system.service.IChatUserInternalService;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Service
@RequiredArgsConstructor
public class ChatUserServiceImpl extends ServiceImpl<ChatUserMapper, ChatUserEntity> implements IChatUserInternalService {

    private final IChatUserGroupService chatUserGroupService;

    @Override
    public IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, UserQuery query) {
        return baseMapper.pageList(userPage,query);
    }

    @Override
    public IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query) {
        return baseMapper.groupPageList(userPage,groupId,query);
    }

    @Override
    public JSONObject resolveChatUser(ChatUserType chatUserType, String chatUserId, Map<String, Object> formData) {
        if (ChatUserType.CHAT_USER.equals(chatUserType)){
            ChatUserEntity chatUser = super.lambdaQuery().select(ChatUserEntity::getUsername,ChatUserEntity::getNickname).eq(ChatUserEntity::getId, chatUserId).one();
            return new JSONObject(Map.of("id", chatUserId,"username", chatUser.getUsername(),"nickname", chatUser.getNickname()));
        }
        if (formData!=null&&formData.containsKey("asker")){
            Object asker = formData.get("asker");
            if (asker instanceof String){
                return new JSONObject(Map.of("id", chatUserId,"username", asker));
            }else if (asker instanceof JSONObject){
                return (JSONObject)asker;
            }
        }
        return new JSONObject(Map.of("id", chatUserId,"username", "游客"));
    }

    @Override
    public List<ChatUserGroup> resolveChatUserGroup(String chatUserId) {
        //TODO
        return List.of();
    }
}
