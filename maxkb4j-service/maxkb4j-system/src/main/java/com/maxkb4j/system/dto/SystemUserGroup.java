package com.maxkb4j.system.dto;

import lombok.Data;

@Data
public class SystemUserGroup {
    private String id;
    private String name;
    private String workspaceId;
    private Integer count;
}
