package com.maxkb4j.system.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.system.dto.ChatUserGroup;

import java.util.List;
import java.util.Map;

public interface IChatUserService {

    JSONObject resolveChatUser(ChatUserType chatUserType, String chatUserId, Map<String, Object> formData);
    List<ChatUserGroup> resolveChatUserGroup(String chatUserId);
}
