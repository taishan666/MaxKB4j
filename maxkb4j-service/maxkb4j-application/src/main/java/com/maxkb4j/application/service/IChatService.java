package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;

public interface IChatService {

    ChatResponse chatWorkFLow(JSONObject workFlow, ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback);
}
