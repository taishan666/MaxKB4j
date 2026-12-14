package com.maxkb4j.system.vo;

import lombok.Data;

@Data
public class UserSimpleVO {
    private String id;
    private String username;
    private String nickname;
    private String source;
    private String systemUserGroupRelationId;
}
