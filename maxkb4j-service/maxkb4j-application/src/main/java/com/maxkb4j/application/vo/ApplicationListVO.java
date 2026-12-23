package com.maxkb4j.application.vo;

import lombok.Data;

import java.util.Date;

@Data
public class ApplicationListVO {
    private String id;
    private String name;
    private String desc;
    private String type;
    private String icon;
    private String nickname;
    private String workspaceId;
    private Date createTime;
    private Date updateTime;
    private Boolean isPublish;
    private Boolean isPortal;
    private int resourceCount;
}
