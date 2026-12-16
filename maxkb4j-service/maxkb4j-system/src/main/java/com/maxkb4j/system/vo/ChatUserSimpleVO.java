package com.maxkb4j.system.vo;

import lombok.Data;

@Data
public class ChatUserSimpleVO  {
    private String id;
    private String nickname;
    private String username;
    private Boolean isActive;
    private String source;
    private Boolean isAuth;
    private String userGroupRelationId;
}
