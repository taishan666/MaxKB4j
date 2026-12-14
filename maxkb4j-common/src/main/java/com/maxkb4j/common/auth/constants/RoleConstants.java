package com.maxkb4j.common.auth.constants;

import com.maxkb4j.common.auth.struct.Role;
import com.maxkb4j.common.auth.struct.RoleMeta;
import lombok.Getter;

import java.util.Map;
import java.util.function.Function;

@Getter
public enum RoleConstants {

    ADMIN(new Role("ADMIN"), new RoleMeta("系统管理员", RoleGroup.SYSTEM_USER)),
    WORKSPACE_MANAGE(new Role("WORKSPACE_MANAGE"), new RoleMeta("工作空间管理员", RoleGroup.SYSTEM_USER)),
    USER(new Role("USER"), new RoleMeta("普通用户", RoleGroup.SYSTEM_USER)),
    EXTENDS_ADMIN(new Role("EXTENDS_ADMIN"), new RoleMeta("继承系统管理员", RoleGroup.SYSTEM_USER)),
    EXTENDS_WORKSPACE_MANAGE(new Role("EXTENDS_WORKSPACE_MANAGE"), new RoleMeta("继承工作空间管理员", RoleGroup.SYSTEM_USER)),
    EXTENDS_USER(new Role("EXTENDS_USER"), new RoleMeta("继承普通用户", RoleGroup.SYSTEM_USER)),

    CHAT_ANONYMOUS_USER(new Role("CHAT_ANONYMOUS_USER"), new RoleMeta("对话匿名用户", RoleGroup.CHAT_USER)),
    CHAT_USER(new Role("CHAT_USER"), new RoleMeta("对话用户", RoleGroup.CHAT_USER)),
    ;

    private final Role value;
    private final RoleMeta meta;

    RoleConstants(Role value, RoleMeta meta) {
        this.value = value;
        this.meta = meta;
    }

    public Function<Map<String, String>, Role> getWorkspaceRole() {
        return kwargs -> new Role(value.getName(), kwargs.get("workspace_id"));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
