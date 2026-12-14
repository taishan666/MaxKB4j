package com.maxkb4j.common.auth.struct;

import com.maxkb4j.common.auth.constants.RoleGroup;

public class RoleMeta {

    private final String desc;
    private final RoleGroup group;

    public RoleMeta(String desc, RoleGroup group) {
        this.desc = desc;
        this.group = group;
    }

    public String getDesc() {
        return desc;
    }

    public RoleGroup getGroup() {
        return group;
    }
}
