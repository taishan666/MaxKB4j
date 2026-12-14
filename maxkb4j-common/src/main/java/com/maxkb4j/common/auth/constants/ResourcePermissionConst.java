package com.maxkb4j.common.auth.constants;

/**
 * 资源权限常量
 */
public final class ResourcePermissionConst {

    // 知识库
    public static final ResourcePermissionGroup KNOWLEDGE_VIEW = new ResourcePermissionGroup(Group.KNOWLEDGE, "VIEW");
    public static final ResourcePermissionGroup KNOWLEDGE_MANAGE = new ResourcePermissionGroup(Group.KNOWLEDGE, "MANAGE");
    public static final ResourcePermissionGroup KNOWLEDGE_FOLDER_VIEW = new ResourcePermissionGroup(Group.KNOWLEDGE, "FOLDER_VIEW");
    public static final ResourcePermissionGroup KNOWLEDGE_FOLDER_MANAGE = new ResourcePermissionGroup(Group.KNOWLEDGE, "FOLDER_MANAGE");

    // 应用
    public static final ResourcePermissionGroup APPLICATION_VIEW = new ResourcePermissionGroup(Group.APPLICATION, "VIEW");
    public static final ResourcePermissionGroup APPLICATION_MANAGE = new ResourcePermissionGroup(Group.APPLICATION, "MANAGE");
    public static final ResourcePermissionGroup APPLICATION_FOLDER_VIEW = new ResourcePermissionGroup(Group.APPLICATION, "FOLDER_VIEW");
    public static final ResourcePermissionGroup APPLICATION_FOLDER_MANAGE = new ResourcePermissionGroup(Group.APPLICATION, "FOLDER_MANAGE");

    // 工具
    public static final ResourcePermissionGroup TOOL_VIEW = new ResourcePermissionGroup(Group.TOOL, "VIEW");
    public static final ResourcePermissionGroup TOOL_MANAGE = new ResourcePermissionGroup(Group.TOOL, "MANAGE");
    public static final ResourcePermissionGroup TOOL_FOLDER_VIEW = new ResourcePermissionGroup(Group.TOOL, "FOLDER_VIEW");
    public static final ResourcePermissionGroup TOOL_FOLDER_MANAGE = new ResourcePermissionGroup(Group.TOOL, "FOLDER_MANAGE");

    // 模型
    public static final ResourcePermissionGroup MODEL_VIEW = new ResourcePermissionGroup(Group.MODEL, "VIEW");
    public static final ResourcePermissionGroup MODEL_MANAGE = new ResourcePermissionGroup(Group.MODEL, "MANAGE");

    private ResourcePermissionConst() {
    }
}
