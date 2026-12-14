package com.maxkb4j.common.auth.constants;

import com.maxkb4j.common.auth.struct.Permission;
import com.maxkb4j.common.auth.struct.PermissionMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 权限枚举
 */
public enum PermissionConstants {

    // ==================== 首页 ====================
    HOMEPAGE_READ(
            new Permission(Group.HOMEPAGE, Group.HOMEPAGE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    HOMEPAGE_EXPORT(
            new Permission(Group.HOMEPAGE, Group.HOMEPAGE, Operate.EXPORT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    SYSTEM_HOMEPAGE_READ(
            new Permission(Group.SYSTEM_HOMEPAGE, Group.SYSTEM_HOMEPAGE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.HOME)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_HOMEPAGE_EXPORT(
            new Permission(Group.SYSTEM_HOMEPAGE, Group.SYSTEM_HOMEPAGE, Operate.EXPORT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.HOME)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 用户管理 ====================
    USER_READ(
            new Permission(Group.USER, Group.USER, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_CREATE(
            new Permission(Group.USER, Group.USER, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_EDIT(
            new Permission(Group.USER, Group.USER, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_DELETE(
            new Permission(Group.USER, Group.USER, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_SET_ROLE(
            new Permission(Group.USER, Group.USER, Operate.SET_ROLE, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_IMPORT(
            new Permission(Group.USER, Group.USER, Operate.IMPORT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 系统用户组 ====================
    SYSTEM_USER_GROUP_READ(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_USER_GROUP_CREATE(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_USER_GROUP_EDIT(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_USER_GROUP_DELETE(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_USER_GROUP_ADD_MEMBER(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.ADD_MEMBER, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SYSTEM_USER_GROUP_REMOVE_MEMBER(
            new Permission(Group.USER_GROUP, Group.USER_GROUP, Operate.REMOVE_MEMBER, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 模型 ====================
    MODEL_READ(
            new Permission(Group.MODEL, Group.MODEL, Operate.READ, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_VIEW))
                    .build()
    ),
    MODEL_CREATE(
            new Permission(Group.MODEL, Group.MODEL, Operate.CREATE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_MANAGE))
                    .build()
    ),
    MODEL_EDIT(
            new Permission(Group.MODEL, Group.MODEL, Operate.EDIT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_MANAGE))
                    .build()
    ),
    MODEL_DELETE(
            new Permission(Group.MODEL, Group.MODEL, Operate.DELETE, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_MANAGE))
                    .build()
    ),
    MODEL_RESOURCE_AUTHORIZATION(
            new Permission(Group.MODEL, Group.MODEL, Operate.AUTH, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_MANAGE))
                    .build()
    ),
    MODEL_RELATE_RESOURCE_VIEW(
            new Permission(Group.MODEL, Group.MODEL, Operate.RELATE_VIEW, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.MODEL_MANAGE))
                    .build()
    ),
    // ==================== 触发器 ====================
    TRIGGER_READ(
            new Permission(Group.TRIGGER, Group.TRIGGER, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    TRIGGER_CREATE(
            new Permission(Group.TRIGGER, Group.TRIGGER, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    TRIGGER_EDIT(
            new Permission(Group.TRIGGER, Group.TRIGGER, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    TRIGGER_DELETE(
            new Permission(Group.TRIGGER, Group.TRIGGER, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    TRIGGER_RECORD(
            new Permission(Group.TRIGGER, Group.TRIGGER, Operate.RECORD, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .build()
    ),
    // ==================== 工具 ====================
    TOOL_READ(
            new Permission(Group.TOOL, Group.TOOL, Operate.READ, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_VIEW))
                    .build()
    ),
    TOOL_CREATE(
            new Permission(Group.TOOL, Group.TOOL, Operate.CREATE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_BATCH_MOVE(
            new Permission(Group.TOOL, Group.TOOL, Operate.BATCH_MOVE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_BATCH_DELETE(
            new Permission(Group.TOOL, Group.TOOL, Operate.BATCH_DELETE, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_EDIT(
            new Permission(Group.TOOL, Group.TOOL, Operate.EDIT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_MOVE(
            new Permission(Group.TOOL, Group.TOOL, Operate.MOVE, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_DELETE(
            new Permission(Group.TOOL, Group.TOOL, Operate.DELETE, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_IMPORT(
            new Permission(Group.TOOL, Group.TOOL, Operate.IMPORT, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_EXPORT(
            new Permission(Group.TOOL, Group.TOOL, Operate.EXPORT, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_RESOURCE_AUTHORIZATION(
            new Permission(Group.TOOL, Group.TOOL, Operate.AUTH, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_RELATE_RESOURCE_VIEW(
            new Permission(Group.TOOL, Group.TOOL, Operate.RELATE_VIEW, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_PUBLISH(
            new Permission(Group.TOOL, Group.TOOL, Operate.PUBLISH, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_EXECUTE_RECORD(
            new Permission(Group.TOOL, Group.TOOL, Operate.RECORD, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    // 工具触发器
    TOOL_TRIGGER_READ(
            new Permission(Group.TOOL, Group.TOOL, Operate.TRIGGER_READ, 13),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_TRIGGER_CREATE(
            new Permission(Group.TOOL, Group.TOOL, Operate.TRIGGER_CREATE, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_VIEW))
                    .build()
    ),
    TOOL_TRIGGER_EDIT(
            new Permission(Group.TOOL, Group.TOOL, Operate.TRIGGER_EDIT, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_VIEW))
                    .build()
    ),
    TOOL_TRIGGER_DELETE(
            new Permission(Group.TOOL, Group.TOOL, Operate.TRIGGER_DELETE, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_VIEW))
                    .build()
    ),
    // ==================== 工具文件夹 ====================
    TOOL_FOLDER_READ(
            new Permission(Group.TOOL, Group.FOLDER, Operate.READ, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_VIEW))
                    .build()
    ),
    TOOL_FOLDER_CREATE(
            new Permission(Group.TOOL, Group.FOLDER, Operate.CREATE, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_FOLDER_EDIT(
            new Permission(Group.TOOL, Group.FOLDER, Operate.EDIT, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_FOLDER_DELETE(
            new Permission(Group.TOOL, Group.FOLDER, Operate.DELETE, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    TOOL_FOLDER_AUTH(
            new Permission(Group.TOOL, Group.FOLDER, Operate.AUTH, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.TOOL_MANAGE))
                    .build()
    ),
    // ==================== 知识库 ====================
    KNOWLEDGE_READ(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_CREATE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_EDIT(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_MOVE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.MOVE, 72),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DELETE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_SYNC(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.SYNC, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_EXPORT(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.EXPORT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_VECTOR(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.VECTOR, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_GENERATE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.GENERATE, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TOKEN(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.TOKEN, 73),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_BATCH_DELETE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.BATCH_DELETE, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_BATCH_MOVE(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.BATCH_MOVE, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_RESOURCE_AUTHORIZATION(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.AUTH, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_RELATE_RESOURCE_VIEW(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.RELATE_VIEW, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库图片与独立配置 ====================
    KNOWLEDGE_MCP_CONFIG(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE, Operate.MCP_CONFIG, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_IMAGE_READ(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.READ, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_IMAGE_CREATE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.CREATE, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_EDIT(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.EDIT, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_DELETE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.DELETE, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.DOWNLOAD, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_GENERATE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.GENERATE, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_VECTOR(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.VECTOR, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_MIGRATE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.MIGRATE, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_TAG(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.TAG, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_REPLACE(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.REPLACE, 23),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_IMAGE_TOKEN(
            new Permission(Group.KNOWLEDGE, Group.IMAGE, Operate.TOKEN, 24),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_SCHEDULED_SYNC_READ(
            new Permission(Group.KNOWLEDGE, Group.SCHEDULED_SYNC, Operate.READ, 25),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_SCHEDULED_SYNC_EDIT(
            new Permission(Group.KNOWLEDGE, Group.SCHEDULED_SYNC, Operate.EDIT, 26),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_STRATEGY_READ(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT_STRATEGY, Operate.READ, 27),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_STRATEGY_EDIT(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT_STRATEGY, Operate.EDIT, 28),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_EXTERNAL_SERVICE_READ(
            new Permission(Group.KNOWLEDGE, Group.EXTERNAL_SERVICE, Operate.READ, 29),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_EXTERNAL_SERVICE_EDIT(
            new Permission(Group.KNOWLEDGE, Group.EXTERNAL_SERVICE, Operate.EDIT, 30),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_SETTING_READ(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE_SETTING, Operate.READ, 31),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_SETTING_EDIT(
            new Permission(Group.KNOWLEDGE, Group.KNOWLEDGE_SETTING, Operate.EDIT, 32),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库文件夹 ====================
    KNOWLEDGE_FOLDER_READ(
            new Permission(Group.KNOWLEDGE, Group.FOLDER, Operate.READ, 33),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_FOLDER_CREATE(
            new Permission(Group.KNOWLEDGE, Group.FOLDER, Operate.CREATE, 34),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_FOLDER_EDIT(
            new Permission(Group.KNOWLEDGE, Group.FOLDER, Operate.EDIT, 35),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_FOLDER_DELETE(
            new Permission(Group.KNOWLEDGE, Group.FOLDER, Operate.DELETE, 36),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_FOLDER_AUTH(
            new Permission(Group.KNOWLEDGE, Group.FOLDER, Operate.AUTH, 37),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库工作流 ====================
    KNOWLEDGE_WORKFLOW_READ(
            new Permission(Group.KNOWLEDGE, Group.WORKFLOW, Operate.READ, 38),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_WORKFLOW_EDIT(
            new Permission(Group.KNOWLEDGE, Group.WORKFLOW, Operate.EDIT, 39),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_WORKFLOW_EXPORT(
            new Permission(Group.KNOWLEDGE, Group.WORKFLOW, Operate.EXPORT, 40),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_WORKFLOW_PUBLISH(
            new Permission(Group.KNOWLEDGE, Group.WORKFLOW, Operate.PUBLISH, 41),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库文档 ====================
    KNOWLEDGE_DOCUMENT_READ(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.READ, 42),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_CREATE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.CREATE, 43),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_EDIT(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.EDIT, 44),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_DELETE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.DELETE, 45),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_SYNC(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.SYNC, 46),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_EXPORT(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.EXPORT, 47),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.DOWNLOAD, 48),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_GENERATE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.GENERATE, 49),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_VECTOR(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.VECTOR, 50),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_MIGRATE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.MIGRATE, 51),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_TAG(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.TAG, 52),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_REPLACE(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.REPLACE, 53),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_DOCUMENT_TOKEN(
            new Permission(Group.KNOWLEDGE, Group.DOCUMENT, Operate.TOKEN, 54),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库命中测试 ====================
    KNOWLEDGE_HIT_TEST(
            new Permission(Group.KNOWLEDGE, Group.HIT_TEST, Operate.READ, 55),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    // ==================== 知识库问题 ====================
    KNOWLEDGE_PROBLEM_READ(
            new Permission(Group.KNOWLEDGE, Group.PROBLEM, Operate.READ, 56),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_PROBLEM_CREATE(
            new Permission(Group.KNOWLEDGE, Group.PROBLEM, Operate.CREATE, 57),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_PROBLEM_EDIT(
            new Permission(Group.KNOWLEDGE, Group.PROBLEM, Operate.EDIT, 58),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_PROBLEM_DELETE(
            new Permission(Group.KNOWLEDGE, Group.PROBLEM, Operate.DELETE, 59),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_PROBLEM_RELATE(
            new Permission(Group.KNOWLEDGE, Group.PROBLEM, Operate.RELATE, 60),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库术语库 ====================
    KNOWLEDGE_TERMBASE_READ(
            new Permission(Group.KNOWLEDGE, Group.TERMBASE, Operate.READ, 61),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_TERMBASE_CREATE(
            new Permission(Group.KNOWLEDGE, Group.TERMBASE, Operate.CREATE, 62),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TERMBASE_EDIT(
            new Permission(Group.KNOWLEDGE, Group.TERMBASE, Operate.EDIT, 63),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TERMBASE_DELETE(
            new Permission(Group.KNOWLEDGE, Group.TERMBASE, Operate.DELETE, 64),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TERMBASE_EXPORT(
            new Permission(Group.KNOWLEDGE, Group.TERMBASE, Operate.EXPORT, 65),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库标签 ====================
    KNOWLEDGE_TAG_READ(
            new Permission(Group.KNOWLEDGE, Group.TAG, Operate.READ, 66),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TAG_CREATE(
            new Permission(Group.KNOWLEDGE, Group.TAG, Operate.CREATE, 67),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TAG_EDIT(
            new Permission(Group.KNOWLEDGE, Group.TAG, Operate.EDIT, 68),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    KNOWLEDGE_TAG_DELETE(
            new Permission(Group.KNOWLEDGE, Group.TAG, Operate.DELETE, 69),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 知识库对话用户 ====================
    KNOWLEDGE_CHAT_USER_READ(
            new Permission(Group.KNOWLEDGE, Group.CHAT_USER, Operate.READ, 70),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_VIEW))
                    .build()
    ),
    KNOWLEDGE_CHAT_USER_EDIT(
            new Permission(Group.KNOWLEDGE, Group.CHAT_USER, Operate.EDIT, 71),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.KNOWLEDGE_MANAGE))
                    .build()
    ),
    // ==================== 资源授权 ====================
    APPLICATION_RESOURCE_PERMISSION_READ(
            new Permission(Group.RESOURCE_PERMISSION, Group.APPLICATION_RESOURCE_PERMISSION, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    APPLICATION_RESOURCE_PERMISSION_EDIT(
            new Permission(Group.RESOURCE_PERMISSION, Group.APPLICATION_RESOURCE_PERMISSION, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    KNOWLEDGE_RESOURCE_PERMISSION_READ(
            new Permission(Group.RESOURCE_PERMISSION, Group.KNOWLEDGE_RESOURCE_PERMISSION, Operate.READ, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    KNOWLEDGE_RESOURCE_PERMISSION_EDIT(
            new Permission(Group.RESOURCE_PERMISSION, Group.KNOWLEDGE_RESOURCE_PERMISSION, Operate.EDIT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    TOOL_RESOURCE_PERMISSION_READ(
            new Permission(Group.RESOURCE_PERMISSION, Group.TOOL_RESOURCE_PERMISSION, Operate.READ, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    TOOL_RESOURCE_PERMISSION_EDIT(
            new Permission(Group.RESOURCE_PERMISSION, Group.TOOL_RESOURCE_PERMISSION, Operate.EDIT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    MODEL_RESOURCE_PERMISSION_READ(
            new Permission(Group.RESOURCE_PERMISSION, Group.MODEL_RESOURCE_PERMISSION, Operate.READ, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    MODEL_RESOURCE_PERMISSION_EDIT(
            new Permission(Group.RESOURCE_PERMISSION, Group.MODEL_RESOURCE_PERMISSION, Operate.EDIT, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 邮件设置 ====================
    EMAIL_SETTING_READ(
            new Permission(Group.EMAIL_SETTING, Group.EMAIL_SETTING, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    EMAIL_SETTING_EDIT(
            new Permission(Group.EMAIL_SETTING, Group.EMAIL_SETTING, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 角色管理 ====================
    ROLE_READ(
            new Permission(Group.ROLE, Group.ROLE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ROLE_CREATE(
            new Permission(Group.ROLE, Group.ROLE, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ROLE_EDIT(
            new Permission(Group.ROLE, Group.ROLE, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ROLE_DELETE(
            new Permission(Group.ROLE, Group.ROLE, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ROLE_ADD_MEMBER(
            new Permission(Group.ROLE, Group.ROLE, Operate.ADD_MEMBER, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ROLE_REMOVE_MEMBER(
            new Permission(Group.ROLE, Group.ROLE, Operate.REMOVE_MEMBER, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 工作空间管理 ====================
    WORKSPACE_READ(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    WORKSPACE_CREATE(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    WORKSPACE_EDIT(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    WORKSPACE_DELETE(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    WORKSPACE_ADD_MEMBER(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.ADD_MEMBER, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    WORKSPACE_REMOVE_MEMBER(
            new Permission(Group.WORKSPACE, Group.WORKSPACE, Operate.REMOVE_MEMBER, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.IAM)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 登录认证 ====================
    LOGIN_AUTH_READ(
            new Permission(Group.LOGIN_AUTH, Group.LOGIN_AUTH, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    LOGIN_AUTH_EDIT(
            new Permission(Group.LOGIN_AUTH, Group.LOGIN_AUTH, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 应用 ====================
    APPLICATION_READ(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_CREATE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_COPY(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.COPY, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_EDIT(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.EDIT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_MOVE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.MOVE, 41),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_DELETE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.DELETE, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_IMPORT(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.IMPORT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_EXPORT(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.EXPORT, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_MCP_CONFIG(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.MCP_CONFIG, 39),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_EXPORT_SKILLS(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.EXPORT_SKILLS, 40),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_PUBLISH(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.PUBLISH, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_BATCH_DELETE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.BATCH_DELETE, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_BATCH_MOVE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.BATCH_MOVE, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_CLEAR_POLICY(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.CLEAR_POLICY, 42),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_RESOURCE_AUTHORIZATION(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.AUTH, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_RELATE_RESOURCE_VIEW(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.RELATE_VIEW, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // 应用触发器
    APPLICATION_TRIGGER_READ(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.TRIGGER_READ, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_TRIGGER_CREATE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.TRIGGER_CREATE, 13),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_TRIGGER_EDIT(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.TRIGGER_EDIT, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_TRIGGER_DELETE(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.TRIGGER_DELETE, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_PORTAL_UP(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.PORTAL_UP, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_PORTAL_DOWN(
            new Permission(Group.APPLICATION, Group.APPLICATION, Operate.PORTAL_DOWN, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 应用文件夹 ====================
    APPLICATION_FOLDER_READ(
            new Permission(Group.APPLICATION, Group.FOLDER, Operate.READ, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_FOLDER_CREATE(
            new Permission(Group.APPLICATION, Group.FOLDER, Operate.CREATE, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE, PermissionScopeConstants.WORKSPACE_RESOURCE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_FOLDER_EDIT(
            new Permission(Group.APPLICATION, Group.FOLDER, Operate.EDIT, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_FOLDER_DELETE(
            new Permission(Group.APPLICATION, Group.FOLDER, Operate.DELETE, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_FOLDER_AUTH(
            new Permission(Group.APPLICATION, Group.FOLDER, Operate.AUTH, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 应用概览 ====================
    APPLICATION_OVERVIEW_READ(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.READ, 23),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_OVERVIEW_EMBED(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.EMBED, 24),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_ACCESS(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.ACCESS, 25),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_DISPLAY(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.DISPLAY, 26),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_API_KEY(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.API_KEY, 27),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_PUBLIC(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.PUBLIC_ACCESS, 28),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_EXPORT(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.EXPORT, 43),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_OVERVIEW_BACKEND_API_ACCESS(
            new Permission(Group.APPLICATION, Group.OVERVIEW, Operate.BACKEND_API_ACCESS, 38),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 应用接入 ====================
    APPLICATION_ACCESS_READ(
            new Permission(Group.APPLICATION, Group.ACCESS, Operate.READ, 29),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_ACCESS_EDIT(
            new Permission(Group.APPLICATION, Group.ACCESS, Operate.EDIT, 30),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 应用对话用户 ====================
    APPLICATION_CHAT_USER_READ(
            new Permission(Group.APPLICATION, Group.CHAT_USER, Operate.READ, 31),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_CHAT_USER_EDIT(
            new Permission(Group.APPLICATION, Group.CHAT_USER, Operate.EDIT, 32),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 应用对话日志 ====================
    APPLICATION_CHAT_LOG_READ(
            new Permission(Group.APPLICATION, Group.CHAT_LOG, Operate.READ, 33),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_VIEW))
                    .build()
    ),
    APPLICATION_CHAT_LOG_ANNOTATION(
            new Permission(Group.APPLICATION, Group.CHAT_LOG, Operate.ANNOTATION, 34),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_CHAT_LOG_EXPORT(
            new Permission(Group.APPLICATION, Group.CHAT_LOG, Operate.EXPORT, 35),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_CHAT_LOG_CLEAR_POLICY(
            new Permission(Group.APPLICATION, Group.CHAT_LOG, Operate.CLEAR_POLICY, 36),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    APPLICATION_CHAT_LOG_ADD_KNOWLEDGE(
            new Permission(Group.APPLICATION, Group.CHAT_LOG, Operate.ADD_KNOWLEDGE, 37),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.WORKSPACE_MANAGE, RoleConstants.USER))
                    .category(Category.WORKSPACE)
                    .scope(List.of(PermissionScopeConstants.WORKSPACE_RESOURCE, PermissionScopeConstants.WORKSPACE))
                    .resourcePermissionGroupList(List.of(ResourcePermissionConst.APPLICATION_MANAGE))
                    .build()
    ),
    // ==================== 其他 ====================
    ABOUT_READ(
            new Permission(Group.OTHER, Group.OTHER, Operate.ABOUT, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.USER, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .roleCategoryMap(Map.of(RoleConstants.ADMIN.name(), Category.OTHER, RoleConstants.USER.name(), Category.OTHER, RoleConstants.WORKSPACE_MANAGE.name(), Category.OTHER))
                    .build()
    ),
    LICENSE_UPDATE(
            new Permission(Group.OTHER, Group.OTHER, Operate.LICENSE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.OTHER)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    SWITCH_LANGUAGE(
            new Permission(Group.OTHER, Group.OTHER, Operate.SWITCH_LANGUAGE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.USER, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .roleCategoryMap(Map.of(RoleConstants.ADMIN.name(), Category.OTHER, RoleConstants.USER.name(), Category.OTHER, RoleConstants.WORKSPACE_MANAGE.name(), Category.OTHER))
                    .build()
    ),
    CHANGE_PASSWORD(
            new Permission(Group.OTHER, Group.OTHER, Operate.CHANGE_PASSWORD, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.USER, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .roleCategoryMap(Map.of(RoleConstants.ADMIN.name(), Category.OTHER, RoleConstants.USER.name(), Category.OTHER, RoleConstants.WORKSPACE_MANAGE.name(), Category.OTHER))
                    .build()
    ),
    SYSTEM_API_KEY_EDIT(
            new Permission(Group.OTHER, Group.OTHER, Operate.SYSTEM_API_KEY, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.USER, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .roleCategoryMap(Map.of(RoleConstants.ADMIN.name(), Category.OTHER, RoleConstants.USER.name(), Category.OTHER, RoleConstants.WORKSPACE_MANAGE.name(), Category.OTHER))
                    .build()
    ),
    PORTAL(
            new Permission(Group.OTHER, Group.OTHER, Operate.PORTAL, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.USER, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .roleCategoryMap(Map.of(RoleConstants.ADMIN.name(), Category.OTHER, RoleConstants.USER.name(), Category.OTHER, RoleConstants.WORKSPACE_MANAGE.name(), Category.OTHER))
                    .build()
    ),
    // ==================== 外观设置 ====================
    APPEARANCE_SETTINGS_READ(
            new Permission(Group.APPEARANCE_SETTINGS, Group.APPEARANCE_SETTINGS, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    APPEARANCE_SETTINGS_EDIT(
            new Permission(Group.APPEARANCE_SETTINGS, Group.APPEARANCE_SETTINGS, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SYSTEM_SETTING)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 对话用户 ====================
    CHAT_USER_READ(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_CREATE(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_SYNC(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.SYNC, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_EDIT(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.EDIT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_DELETE(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.DELETE, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_GROUP(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.USER_GROUP, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_QUOTA_SETTING(
            new Permission(Group.CHAT_USER, Group.CHAT_USER, Operate.QUOTA_SETTING, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 对话用户组 ====================
    USER_GROUP_READ(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_GROUP_CREATE(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_GROUP_EDIT(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_GROUP_DELETE(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_GROUP_ADD_MEMBER(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.ADD_MEMBER, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    USER_GROUP_REMOVE_MEMBER(
            new Permission(Group.CHAT_USER_GROUP, Group.CHAT_USER_GROUP, Operate.REMOVE_MEMBER, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN, RoleConstants.WORKSPACE_MANAGE))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 对话用户认证 ====================
    CHAT_USER_AUTH_READ(
            new Permission(Group.CHAT_USER_AUTH, Group.CHAT_USER_AUTH, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    CHAT_USER_AUTH_EDIT(
            new Permission(Group.CHAT_USER_AUTH, Group.CHAT_USER_AUTH, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    PORTAL_READ(
            new Permission(Group.PORTAL, Group.PORTAL, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    PORTAL_EDIT(
            new Permission(Group.PORTAL, Group.PORTAL, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.CHAT_CLIENT)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    // ==================== 共享工具 ====================
    SHARED_TOOL_READ(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_CREATE(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_EDIT(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_DELETE(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_IMPORT(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.IMPORT, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_EXPORT(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.EXPORT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_PUBLISH(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.PUBLISH, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.RELATE_VIEW, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_EXECUTE_RECORD(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.RECORD, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_TOOL_TO_WORKSPACE(
            new Permission(Group.SYSTEM_SHARED_TOOL, Group.SYSTEM_SHARED_TOOL, Operate.TO_WORKSPACE, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 共享知识库 ====================
    SHARED_KNOWLEDGE_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_SYNC(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.SYNC, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_VECTOR(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.VECTOR, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_EXPORT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.EXPORT, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_GENERATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.GENERATE, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.DELETE, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.RELATE_VIEW, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TO_WORKSPACE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.TO_WORKSPACE, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_MCP_CONFIG(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.MCP_CONFIG, 63),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TOKEN(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE, Operate.TOKEN, 65),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库工作流
    SHARED_KNOWLEDGE_WORKFLOW_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_WORKFLOW, Operate.READ, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_WORKFLOW_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_WORKFLOW, Operate.EDIT, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_WORKFLOW_EXPORT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_WORKFLOW, Operate.EXPORT, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_WORKFLOW_PUBLISH(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_WORKFLOW, Operate.PUBLISH, 13),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库文档
    SHARED_KNOWLEDGE_DOCUMENT_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.READ, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.CREATE, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.EDIT, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.DELETE, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_SYNC(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.SYNC, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_EXPORT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.EXPORT, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.DOWNLOAD, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_GENERATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.GENERATE, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_VECTOR(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.VECTOR, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_MIGRATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.MIGRATE, 23),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_TAG(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.TAG, 24),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_REPLACE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.REPLACE, 25),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_TOKEN(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT, Operate.TOKEN, 26),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库标签
    SHARED_KNOWLEDGE_TAG_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TAG, Operate.READ, 27),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TAG_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TAG, Operate.CREATE, 28),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TAG_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TAG, Operate.EDIT, 29),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TAG_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TAG, Operate.DELETE, 30),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库问题
    SHARED_KNOWLEDGE_PROBLEM_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_PROBLEM, Operate.READ, 31),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_PROBLEM_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_PROBLEM, Operate.CREATE, 32),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_PROBLEM_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_PROBLEM, Operate.EDIT, 33),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_PROBLEM_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_PROBLEM, Operate.DELETE, 34),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_PROBLEM_RELATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_PROBLEM, Operate.RELATE, 35),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库术语库
    SHARED_KNOWLEDGE_TERMBASE_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TERMBASE, Operate.READ, 36),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TERMBASE_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TERMBASE, Operate.CREATE, 37),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TERMBASE_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TERMBASE, Operate.EDIT, 38),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TERMBASE_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TERMBASE, Operate.DELETE, 39),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_TERMBASE_EXPORT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_TERMBASE, Operate.EXPORT, 40),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库命中测试
    SHARED_KNOWLEDGE_HIT_TEST(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_HIT_TEST, Operate.READ, 41),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库对话用户
    SHARED_KNOWLEDGE_CHAT_USER_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_CHAT_USER, Operate.READ, 42),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_CHAT_USER_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_CHAT_USER, Operate.EDIT, 43),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.READ, 44),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_CREATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.CREATE, 45),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.EDIT, 46),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_DELETE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.DELETE, 47),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.DOWNLOAD, 48),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_GENERATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.GENERATE, 49),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_VECTOR(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.VECTOR, 50),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_MIGRATE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.MIGRATE, 51),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_TAG(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.TAG, 52),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_REPLACE(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.REPLACE, 53),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_IMAGE_TOKEN(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_IMAGE, Operate.TOKEN, 54),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库外部检索服务
    SHARED_KNOWLEDGE_EXTERNAL_SERVICE_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_EXTERNAL_SERVICE, Operate.READ, 55),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_EXTERNAL_SERVICE_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_EXTERNAL_SERVICE, Operate.EDIT, 56),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库设置
    SHARED_KNOWLEDGE_SETTING_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE_SETTING, Operate.READ, 57),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_SETTING_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_KNOWLEDGE_SETTING, Operate.EDIT, 58),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库文档处理策略
    SHARED_KNOWLEDGE_DOCUMENT_STRATEGY_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT_STRATEGY, Operate.READ, 59),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_DOCUMENT_STRATEGY_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_DOCUMENT_STRATEGY, Operate.EDIT, 60),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 共享知识库定时同步
    SHARED_KNOWLEDGE_SCHEDULED_SYNC_READ(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_SCHEDULED_SYNC, Operate.READ, 61),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_KNOWLEDGE_SCHEDULED_SYNC_EDIT(
            new Permission(Group.SYSTEM_SHARED_KNOWLEDGE, Group.SYSTEM_SHARED_SCHEDULED_SYNC, Operate.EDIT, 62),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 共享模型 ====================
    SHARED_MODEL_READ(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_MODEL_CREATE(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.CREATE, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_MODEL_EDIT(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.EDIT, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_MODEL_DELETE(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.DELETE, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_MODEL_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.RELATE_VIEW, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    SHARED_MODEL_TO_WORKSPACE(
            new Permission(Group.SYSTEM_SHARED_MODEL, Group.SYSTEM_SHARED_MODEL, Operate.TO_WORKSPACE, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.SHARED)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 资源管理 - 应用 ====================
    RESOURCE_APPLICATION_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_EDIT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_DELETE(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.DELETE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_EXPORT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.EXPORT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_MCP_CONFIG(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.MCP_CONFIG, 30),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_EXPORT_SKILLS(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.EXPORT_SKILLS, 31),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_COPY(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.COPY, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_AUTH(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.AUTH, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_PUBLISH(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.PUBLISH, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_TRIGGER_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.TRIGGER_READ, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_TRIGGER_CREATE(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.TRIGGER_CREATE, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_TRIGGER_EDIT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.TRIGGER_EDIT, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_TRIGGER_DELETE(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.TRIGGER_DELETE, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.RELATE_VIEW, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_PORTAL_UP(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.PORTAL_UP, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_PORTAL_DOWN(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_RES_APPLICATION, Operate.PORTAL_DOWN, 13),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 应用概览
    RESOURCE_APPLICATION_OVERVIEW_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.READ, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_EMBED(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.EMBED, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_ACCESS(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.ACCESS, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_DISPLAY(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.DISPLAY, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_API_KEY(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.API_KEY, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_PUBLIC(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.PUBLIC_ACCESS, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_EXPORT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.EXPORT, 32),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_OVERVIEW_BACKEND_API_ACCESS(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_OVERVIEW, Operate.BACKEND_API_ACCESS, 29),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 应用接入
    RESOURCE_APPLICATION_ACCESS_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_ACCESS, Operate.READ, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_ACCESS_EDIT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_ACCESS, Operate.EDIT, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 应用对话用户
    RESOURCE_APPLICATION_CHAT_USER_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_USER, Operate.READ, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_CHAT_USER_EDIT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_USER, Operate.EDIT, 23),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 应用对话日志
    RESOURCE_APPLICATION_CHAT_LOG_READ(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_LOG, Operate.READ, 24),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_CHAT_LOG_ADD_KNOWLEDGE(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_LOG, Operate.ADD_KNOWLEDGE, 25),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_CHAT_LOG_ANNOTATION(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_LOG, Operate.ANNOTATION, 26),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_CHAT_LOG_EXPORT(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_LOG, Operate.EXPORT, 27),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_APPLICATION_CHAT_LOG_CLEAR_POLICY(
            new Permission(Group.SYSTEM_RES_APPLICATION, Group.SYSTEM_CHAT_LOG, Operate.CLEAR_POLICY, 28),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 资源管理 - 知识库 ====================
    RESOURCE_KNOWLEDGE_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.DELETE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_SYNC(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.SYNC, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_EXPORT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.EXPORT, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_PUBLISH(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.PUBLISH, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_VECTOR(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.VECTOR, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_GENERATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.GENERATE, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_AUTH(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.AUTH, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.RELATE_VIEW, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库工作流
    RESOURCE_KNOWLEDGE_WORKFLOW_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_WORKFLOW, Operate.READ, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_WORKFLOW_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_WORKFLOW, Operate.EDIT, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_WORKFLOW_EXPORT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_WORKFLOW, Operate.EXPORT, 12),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_WORKFLOW_PUBLISH(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_WORKFLOW, Operate.PUBLISH, 13),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库文档
    RESOURCE_KNOWLEDGE_DOCUMENT_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.READ, 14),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_CREATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.CREATE, 15),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.EDIT, 16),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.DELETE, 17),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_SYNC(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.SYNC, 18),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_EXPORT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.EXPORT, 19),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.DOWNLOAD, 20),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_GENERATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.GENERATE, 21),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_VECTOR(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.VECTOR, 22),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_MIGRATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.MIGRATE, 23),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_TAG(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.TAG, 24),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_REPLACE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.REPLACE, 25),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_TOKEN(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT, Operate.TOKEN, 26),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库命中测试
    RESOURCE_KNOWLEDGE_HIT_TEST(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_HIT_TEST, Operate.READ, 27),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库问题
    RESOURCE_KNOWLEDGE_PROBLEM_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_PROBLEM, Operate.READ, 28),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_PROBLEM_CREATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_PROBLEM, Operate.CREATE, 29),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_PROBLEM_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_PROBLEM, Operate.EDIT, 30),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_PROBLEM_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_PROBLEM, Operate.DELETE, 31),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_PROBLEM_RELATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_PROBLEM, Operate.RELATE, 32),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库术语库
    RESOURCE_KNOWLEDGE_TERMBASE_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TERMBASE, Operate.READ, 33),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TERMBASE_CREATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TERMBASE, Operate.CREATE, 34),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TERMBASE_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TERMBASE, Operate.EDIT, 35),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TERMBASE_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TERMBASE, Operate.DELETE, 36),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TERMBASE_EXPORT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TERMBASE, Operate.EXPORT, 37),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库标签
    RESOURCE_KNOWLEDGE_TAG_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TAG, Operate.READ, 38),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TAG_CREATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TAG, Operate.CREATE, 39),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TAG_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TAG, Operate.EDIT, 40),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_TAG_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_TAG, Operate.DELETE, 41),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库对话用户
    RESOURCE_KNOWLEDGE_CHAT_USER_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_CHAT_USER, Operate.READ, 42),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_CHAT_USER_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_CHAT_USER, Operate.EDIT, 43),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 系统知识库独立功能权限；已有权限 ID 和位序保持不变。
    RESOURCE_KNOWLEDGE_MCP_CONFIG(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.MCP_CONFIG, 44),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.READ, 46),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_CREATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.CREATE, 47),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.EDIT, 48),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_DELETE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.DELETE, 49),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_DOWNLOAD_SOURCE_FILE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.DOWNLOAD, 50),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_GENERATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.GENERATE, 51),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_VECTOR(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.VECTOR, 52),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_MIGRATE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.MIGRATE, 53),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_TAG(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.TAG, 54),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_REPLACE(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.REPLACE, 55),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_IMAGE_TOKEN(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_IMAGE, Operate.TOKEN, 56),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_SCHEDULED_SYNC_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_SCHEDULED_SYNC, Operate.READ, 57),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_SCHEDULED_SYNC_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_SCHEDULED_SYNC, Operate.EDIT, 58),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_STRATEGY_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT_STRATEGY, Operate.READ, 59),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_DOCUMENT_STRATEGY_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_DOCUMENT_STRATEGY, Operate.EDIT, 60),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_EXTERNAL_SERVICE_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_EXTERNAL_SERVICE, Operate.READ, 61),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_EXTERNAL_SERVICE_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_EXTERNAL_SERVICE, Operate.EDIT, 62),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_SETTING_READ(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_KNOWLEDGE_SETTING, Operate.READ, 63),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_KNOWLEDGE_SETTING_EDIT(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_KNOWLEDGE_SETTING, Operate.EDIT, 64),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // 资源管理 - 知识库分词索引
    RESOURCE_KNOWLEDGE_TOKEN(
            new Permission(Group.SYSTEM_RES_KNOWLEDGE, Group.SYSTEM_RES_KNOWLEDGE, Operate.TOKEN, 65),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 资源管理 - 工具 ====================
    RESOURCE_TOOL_READ(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_EDIT(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_DELETE(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.DELETE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_EXPORT(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.EXPORT, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_PUBLISH(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.PUBLISH, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_AUTH(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.AUTH, 5),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.RELATE_VIEW, 6),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_EXECUTE_RECORD(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.RECORD, 7),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_TRIGGER_READ(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.TRIGGER_READ, 8),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_TRIGGER_CREATE(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.TRIGGER_CREATE, 9),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_TRIGGER_EDIT(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.TRIGGER_EDIT, 10),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_TOOL_TRIGGER_DELETE(
            new Permission(Group.SYSTEM_RES_TOOL, Group.SYSTEM_RES_TOOL, Operate.TRIGGER_DELETE, 11),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 资源管理 - 模型 ====================
    RESOURCE_MODEL_READ(
            new Permission(Group.SYSTEM_RES_MODEL, Group.SYSTEM_RES_MODEL, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_MODEL_EDIT(
            new Permission(Group.SYSTEM_RES_MODEL, Group.SYSTEM_RES_MODEL, Operate.EDIT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_MODEL_DELETE(
            new Permission(Group.SYSTEM_RES_MODEL, Group.SYSTEM_RES_MODEL, Operate.DELETE, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_MODEL_AUTH(
            new Permission(Group.SYSTEM_RES_MODEL, Group.SYSTEM_RES_MODEL, Operate.AUTH, 3),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    RESOURCE_MODEL_RELATE_RESOURCE_VIEW(
            new Permission(Group.SYSTEM_RES_MODEL, Group.SYSTEM_RES_MODEL, Operate.RELATE_VIEW, 4),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.RESOURCE)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .isEe(Edition.IS_EE)
                    .build()
    ),
    // ==================== 操作日志 ====================
    OPERATION_LOG_READ(
            new Permission(Group.OPERATION_LOG, Group.OPERATION_LOG, Operate.READ, 0),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.OPERATION_LOG)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    OPERATION_LOG_EXPORT(
            new Permission(Group.OPERATION_LOG, Group.OPERATION_LOG, Operate.EXPORT, 1),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.OPERATION_LOG)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    OPERATION_LOG_CLEAR_POLICY(
            new Permission(Group.OPERATION_LOG, Group.OPERATION_LOG, Operate.CLEAR_POLICY, 2),
            PermissionMeta.builder()
                    .roleList(List.of(RoleConstants.ADMIN))
                    .category(Category.OPERATION_LOG)
                    .scope(List.of(PermissionScopeConstants.SYSTEM))
                    .build()
    ),
    ;

    private final Permission value;
    private final PermissionMeta meta;

    PermissionConstants(Permission value, PermissionMeta meta) {
        this.value = value;
        this.meta = meta;
    }

    public Permission getValue() {
        return value;
    }

    public PermissionMeta getMeta() {
        return meta;
    }

    private Function<Map<String, String>, Permission> buildWorkspacePermission(String resourceIdKey) {
        return kwargs -> new Permission(
                value.getGroup(),
                value.getSubGroup(),
                value.getOperate(),
                value.getBitIndex(),
                kwargs.get("workspace_id"),
                resourceIdKey == null ? null : kwargs.get(resourceIdKey),
                null);
    }

    public Function<Map<String, String>, Permission> getWorkspaceApplicationPermission() {
        return buildWorkspacePermission("application_id");
    }

    public Function<Map<String, String>, Permission> getWorkspaceKnowledgePermission() {
        return buildWorkspacePermission("knowledge_id");
    }

    public Function<Map<String, String>, Permission> getWorkspaceModelPermission() {
        return buildWorkspacePermission("model_id");
    }

    public Function<Map<String, String>, Permission> getWorkspaceToolPermission() {
        return buildWorkspacePermission("tool_id");
    }

    public Function<Map<String, String>, Permission> getWorkspacePermission() {
        return buildWorkspacePermission(null);
    }

    /**
     * 工作空间管理员的特权权限
     *
     * @return 工作空间管理员特权权限
     */
    public Function<Map<String, String>, Permission> getWorkspacePermissionWorkspaceManageRole() {
        return kwargs -> new Permission(
                value.getGroup(),
                value.getSubGroup(),
                value.getOperate(),
                value.getBitIndex(),
                kwargs.get("workspace_id"),
                null,
                RoleConstants.WORKSPACE_MANAGE.toString());
    }

    public static Map<String, List<PermissionConstants>> groupByAllResourcePermissions() {
        Map<String, List<PermissionConstants>> grouped = new LinkedHashMap<>();
        for (PermissionConstants permission : values()) {
            List<ResourcePermissionGroup> groups = permission.getMeta().getResourcePermissionGroupList();
            if (groups == null || groups.isEmpty()) {
                continue;
            }
            for (ResourcePermissionGroup group : groups) {
                grouped.computeIfAbsent(group.toString(), key -> new ArrayList<>()).add(permission);
            }
        }
        return grouped;
    }

    public static Map<PermissionScopeConstants, List<PermissionConstants>> groupPermissionsByScope() {
        Map<PermissionScopeConstants, List<PermissionConstants>> grouped = new LinkedHashMap<>();
        for (PermissionConstants permission : values()) {
            List<PermissionScopeConstants> scopes = permission.getMeta().getScope();
            if (scopes == null || scopes.isEmpty()) {
                continue;
            }
            for (PermissionScopeConstants scope : scopes) {
                grouped.computeIfAbsent(scope, key -> new ArrayList<>()).add(permission);
            }
        }
        return grouped;
    }

    public static Map<String, List<PermissionConstants>> groupPermissionsByRole() {
        Map<String, List<PermissionConstants>> grouped = new LinkedHashMap<>();
        for (PermissionConstants permission : values()) {
            List<RoleConstants> roles = permission.getMeta().getRoleList();
            if (roles == null || roles.isEmpty()) {
                continue;
            }
            for (RoleConstants role : roles) {
                grouped.computeIfAbsent(role.toString(), key -> new ArrayList<>()).add(permission);
            }
        }
        return grouped;
    }

    /**
     * 权限字符串与权限对象的Map
     */
    public static final Map<String, PermissionConstants> PERMISSION_STR_MAP = Arrays.stream(values())
            .collect(Collectors.toMap(
                    permission -> permission.getValue().toString(),
                    permission -> permission,
                    (first, second) -> second,
                    LinkedHashMap::new));

    /**
     * 资源组Map
     */
    public static final Map<String, List<PermissionConstants>> RESOURCE_PERMISSION_MAP = groupByAllResourcePermissions();

    /**
     * 权限 SCOPE Map
     */
    public static final Map<PermissionScopeConstants, List<PermissionConstants>> SCOPE_PERMISSION_MAP = groupPermissionsByScope();

    /**
     * 角色 Map
     */
    public static final Map<String, List<PermissionConstants>> ROLE_PERMISSION_MAP = groupPermissionsByRole();
}
