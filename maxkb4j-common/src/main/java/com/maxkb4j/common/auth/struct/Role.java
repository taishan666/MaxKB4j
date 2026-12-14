package com.maxkb4j.common.auth.struct;

import java.util.Objects;

public final class Role {

    private final String name;
    private final String workspaceId;

    public Role(String name) {
        this(name, null);
    }

    public Role(String name, String workspaceId) {
        this.name = name;
        this.workspaceId = workspaceId;
    }

    public String getName() {
        return name;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    @Override
    public String toString() {
        return workspaceId == null || workspaceId.isEmpty() ? name : name + ":w:" + workspaceId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Role)) {
            return false;
        }
        return toString().equals(o.toString());
    }

    @Override
    public int hashCode() {
        return Objects.hash(toString());
    }
}
