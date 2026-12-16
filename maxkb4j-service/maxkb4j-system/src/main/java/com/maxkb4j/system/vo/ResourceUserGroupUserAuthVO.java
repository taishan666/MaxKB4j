package com.maxkb4j.system.vo;

import lombok.Data;

import java.util.Date;

@Data
public class ResourceUserGroupUserAuthVO {
    private String id;
    private String username;
    private String nickname;
    private String source;
    private Boolean isActive;
    private Boolean isAuth;
    private Date createTime;
}
