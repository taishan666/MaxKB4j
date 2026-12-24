package com.maxkb4j.system.vo;

import lombok.Data;

@Data
public class ResourcePermissionUpdateVO {
    private String userId;
    private String permission;
    private Boolean includeChildren;
}
