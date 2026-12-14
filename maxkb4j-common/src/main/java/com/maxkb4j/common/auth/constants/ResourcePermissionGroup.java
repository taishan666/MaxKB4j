package com.maxkb4j.common.auth.constants;

import lombok.Getter;

/**
 * 资源权限组
 */
public record ResourcePermissionGroup(Group resource, String permission) {

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ResourcePermissionGroup that)) {
            return false;
        }
        return String.valueOf(this.permission).equals(String.valueOf(that.permission))
                && String.valueOf(this.resource).equals(String.valueOf(that.resource));
    }

    @Override
    public String toString() {
        return resource + "_" + permission;
    }
}
