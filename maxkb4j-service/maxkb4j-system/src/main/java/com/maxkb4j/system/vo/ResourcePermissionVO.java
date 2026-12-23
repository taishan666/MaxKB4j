package com.maxkb4j.system.vo;

import lombok.Data;

import java.util.List;

@Data
public class ResourcePermissionVO {
    private String workspaceId;
    private String authTargetType;
    private String targetId;
    private String authType;
    private List<String> permissionList;
}
