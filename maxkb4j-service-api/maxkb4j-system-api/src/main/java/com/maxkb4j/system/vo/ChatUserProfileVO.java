package com.maxkb4j.system.vo;

import com.alibaba.fastjson.JSONObject;
import lombok.Data;

@Data
public class ChatUserProfileVO {
    private String id;
    private String email;

    private String phone;

    private String nickname;

    private String username;

    private String source;

    /**
     * 用户语言偏好（如 zh-CN / en-US）
     */
    private String language;

    private Boolean isEditPassword;

    private JSONObject tokenQuota;
}
