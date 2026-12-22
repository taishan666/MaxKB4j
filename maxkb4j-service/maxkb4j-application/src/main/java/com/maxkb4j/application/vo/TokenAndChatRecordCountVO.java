package com.maxkb4j.application.vo;

import com.alibaba.fastjson.JSONObject;
import lombok.Data;

@Data
public class TokenAndChatRecordCountVO {
    private JSONObject asker;
    private Integer chatRecordCount;
    private Integer totalTokens;
    private String chatUserId;
    private String chatUserType;

}
