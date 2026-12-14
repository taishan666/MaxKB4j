package com.maxkb4j.common.auth.struct;

import com.maxkb4j.common.auth.constants.Group;
import com.maxkb4j.common.auth.constants.Operate;
import lombok.Getter;

import java.util.Objects;

/**
 * 权限信息
 */
@Getter
public final class Permission {

    private final Group group;
    private final Group subGroup;
    private final Operate operate;
    private final int bitIndex;
    private final String workspaceId;
    private final String resourceId;
    private final String flag;

    public Permission(Group group, Group subGroup, Operate operate, int bitIndex) {
        this(group, subGroup, operate, bitIndex, null, null, null);
    }

    public Permission(Group group, Group subGroup, Operate operate, int bitIndex, String workspaceId, String resourceId,
                      String flag) {
        this.group = group;
        this.subGroup = subGroup;
        this.operate = operate;
        this.bitIndex = bitIndex;
        this.workspaceId = workspaceId;
        this.resourceId = resourceId;
        this.flag = flag;
    }

    public long bit() {
        return 1L << bitIndex;
    }

    public String getResourcePermissionKey(String workspaceId,String resourceId) {
        String workspace = isBlank(workspaceId) ? "" : ":w:" + workspaceId;
        String resource = isBlank(resourceId) ? "" : ":r:" + resourceId;
        String flagPart = isBlank(flag) ? "" : "_" + flag;
        return group + flagPart + workspace + resource;
    }

    @Override
    public String toString() {
        String sub = Objects.equals(subGroup, group) ? "" : "_" + subGroup;
        String flagPart = isBlank(flag) ? "" : "_" + flag;
        String operatePart = operate == null ? "" : ":" + operate;
        return group + sub + operatePart + flagPart;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Permission that)) {
            return false;
        }
        return bitIndex == that.bitIndex
                && group == that.group
                && subGroup == that.subGroup
                && operate == that.operate
                && Objects.equals(workspaceId, that.workspaceId)
                && Objects.equals(resourceId, that.resourceId)
                && Objects.equals(flag, that.flag);
    }

    @Override
    public int hashCode() {
        return Objects.hash(group, subGroup, operate, bitIndex, workspaceId, resourceId, flag);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }
}
