package com.maxkb4j.core.support.vo;

import lombok.Data;

@Data
public class UserGroupResourceAuthVO {
    private String id;
    private String name;
    private Boolean isAuth;
    private Integer authorizedCount;
}
