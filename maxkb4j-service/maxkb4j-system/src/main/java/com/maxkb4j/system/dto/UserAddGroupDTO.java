package com.maxkb4j.system.dto;

import lombok.Data;

import java.util.List;

@Data
public class UserAddGroupDTO {

    private List<String> ids;
    private List<String> userGroupIds;
    private Boolean isAppend;
}
