package com.maxkb4j.system.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.enums.ChatUserType;

import java.util.Map;

public interface IChatUserApi {

    JSONObject resolveChatUser(ChatUserType chatUserType, String chatUserId, Map<String, Object> formData);
}
