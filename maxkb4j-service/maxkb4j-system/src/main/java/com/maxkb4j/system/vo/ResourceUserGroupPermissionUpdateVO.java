package com.maxkb4j.system.vo;

import lombok.Data;

@Data
public class ResourceUserGroupPermissionUpdateVO {

    private String userGroupId;

    private String permission;

    private Boolean includeChildren;
}
