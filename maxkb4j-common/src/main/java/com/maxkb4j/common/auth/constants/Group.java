package com.maxkb4j.common.auth.constants;

import lombok.Getter;

/**
 * 权限分组常量，用于菜单和权限分类
 * 使用方式：
 * - 无子分组: group=Group.TOOL, subGroup=Group.TOOL
 * - 有子分组: group=Group.TOOL, subGroup=Group.FOLDER
 */
@Getter
public enum Group {

    // 用户管理
    USER("USER_MANAGEMENT", "User Management"),

    // 资源主分组
    APPLICATION("APPLICATION", "Application"),
    KNOWLEDGE("KNOWLEDGE", "Knowledge"),
    MODEL("MODEL", "Model"),
    TOOL("TOOL", "Tool"),
    TRIGGER("TRIGGER", "Trigger"),

    // 子分组 - 文件夹
    FOLDER("FOLDER", "Folder"),

    // 子分组 - 知识库
    IMAGE("IMAGE", "Image"),
    SCHEDULED_SYNC("SCHEDULED_SYNC", "Scheduled synchronization"),
    DOCUMENT_STRATEGY("DOCUMENT_STRATEGY", "Document processing strategy"),
    EXTERNAL_SERVICE("EXTERNAL_SERVICE", "External service"),
    KNOWLEDGE_SETTING("KNOWLEDGE_SETTING", "Knowledge settings"),
    DOCUMENT("DOCUMENT", "Document"),
    WORKFLOW("WORKFLOW", "Workflow"),
    TAG("TAG", "Tag"),
    PROBLEM("PROBLEM", "Problem"),
    TERMBASE("TERMBASE", "Termbase"),
    HIT_TEST("HIT_TEST", "Hit-Test"),

    // 子分组 - 应用
    OVERVIEW("OVERVIEW", "Overview"),
    ACCESS("ACCESS", "Application Access"),
    CHAT_LOG("CHAT_LOG", "Conversation log"),
    CHAT_USER("CHAT_USER", "Dialogue users"),

    // 子分组 - 对话用户（知识库）
    KNOWLEDGE_CHAT_USER("KNOWLEDGE_CHAT_USER", "Dialogue users"),

    // 系统功能分组
    ROLE("ROLE", "Role Management"),
    WORKSPACE("WORKSPACE", "Workspace"),
    USER_GROUP("USER_GROUP", "User Group"),
    EMAIL_SETTING("EMAIL_SETTING", "Email Setting"),
    LOGIN_AUTH("LOGIN_AUTH", "Login Auth"),
    APPEARANCE_SETTINGS("APPEARANCE_SETTINGS", "Appearance Settings"),
    DISPLAY_SETTINGS("DISPLAY_SETTINGS", "Display Settings"),

    // 对话相关
    CHAT_USER_GROUP("CHAT_USER_GROUP", "Chat User Group"),
    CHAT_USER_AUTH("CHAT_USER_AUTH", "Chat User Auth"),
    PORTAL("PORTAL", "Portal Setting"),
    // 其他
    OTHER("OTHER", "Other"),
    HOMEPAGE("HOMEPAGE", "Home page"),
    SYSTEM_HOMEPAGE("SYSTEM_HOMEPAGE", "Home page"),
    OPERATION_LOG("OPERATION_LOG", "Operation Log"),

    // 资源授权分组
    RESOURCE_PERMISSION("RESOURCE_PERMISSION", "Resource Permission"),
    APPLICATION_RESOURCE_PERMISSION("APPLICATION_RESOURCE_PERMISSION", "Application"),
    KNOWLEDGE_RESOURCE_PERMISSION("KNOWLEDGE_RESOURCE_PERMISSION", "Knowledge"),
    TOOL_RESOURCE_PERMISSION("TOOL_RESOURCE_PERMISSION", "Tool"),
    MODEL_RESOURCE_PERMISSION("MODEL_RESOURCE_PERMISSION", "Model"),

    // 工作空间分组
    WORKSPACE_ROLE("WORKSPACE_ROLE", "Role Management"),
    WORKSPACE_WORKSPACE("WORKSPACE_WORKSPACE", "Workspace"),
    WORKSPACE_USER_GROUP("WORKSPACE_USER_GROUP", "User Group"),
    WORKSPACE_RESOURCE_PERMISSION("WORKSPACE_RESOURCE_PERMISSION", "Resource Permission"),
    WORKSPACE_CHAT_USER("WORKSPACE_CHAT_USER", "Chat User"),
    WORKSPACE_CHAT_USER_GROUP("WORKSPACE_CHAT_USER_GROUP", "Chat User Group"),

    // 用户级分组
    USER_HOMEPAGE("USER_HOMEPAGE", "Home page"),
    USER_APPLICATION("USER_APPLICATION", "Application"),
    USER_KNOWLEDGE("USER_KNOWLEDGE", "Knowledge"),
    USER_MODEL("USER_MODEL", "Model"),
    USER_TOOL("USER_TOOL", "Tool"),
    USER_OTHER("USER_OTHER", "Other"),

    // 共享资源分组（SYSTEM_SHARED 前缀）
    SYSTEM_SHARED_KNOWLEDGE("SYSTEM_SHARED_KNOWLEDGE", "Knowledge"),
    SYSTEM_SHARED_MODEL("SYSTEM_SHARED_MODEL", "Model"),
    SYSTEM_SHARED_TOOL("SYSTEM_SHARED_TOOL", "Tool"),
    SYSTEM_SHARED_WORKFLOW("SYSTEM_SHARED_WORKFLOW", "Workflow"),
    SYSTEM_SHARED_DOCUMENT("SYSTEM_SHARED_DOCUMENT", "Document"),
    SYSTEM_SHARED_TAG("SYSTEM_SHARED_TAG", "Tag"),
    SYSTEM_SHARED_PROBLEM("SYSTEM_SHARED_PROBLEM", "Problem"),
    SYSTEM_SHARED_TERMBASE("SYSTEM_SHARED_TERMBASE", "Termbase"),
    SYSTEM_SHARED_HIT_TEST("SYSTEM_SHARED_HIT_TEST", "Hit-Test"),
    SYSTEM_SHARED_CHAT_USER("SYSTEM_SHARED_CHAT_USER", "Dialogue users"),
    SYSTEM_SHARED_IMAGE("SYSTEM_SHARED_IMAGE", "Image"),
    SYSTEM_SHARED_EXTERNAL_SERVICE("SYSTEM_SHARED_EXTERNAL_SERVICE", "External service"),
    SYSTEM_SHARED_KNOWLEDGE_SETTING("SYSTEM_SHARED_KNOWLEDGE_SETTING", "Knowledge settings"),
    SYSTEM_SHARED_DOCUMENT_STRATEGY("SYSTEM_SHARED_DOCUMENT_STRATEGY", "Document processing strategy"),
    SYSTEM_SHARED_SCHEDULED_SYNC("SYSTEM_SHARED_SCHEDULED_SYNC", "Scheduled synchronization"),

    // 资源管理分组
    SYSTEM_RES_APPLICATION("SYSTEM_RESOURCE_APPLICATION", "Application"),
    SYSTEM_RES_KNOWLEDGE("SYSTEM_RESOURCE_KNOWLEDGE", "Knowledge"),
    SYSTEM_RES_TOOL("SYSTEM_RESOURCE_TOOL", "Tool"),
    SYSTEM_RES_MODEL("SYSTEM_RESOURCE_MODEL", "Model"),

    // 系统资源子分组
    SYSTEM_IMAGE("SYSTEM_IMAGE", "Image"),
    SYSTEM_SCHEDULED_SYNC("SYSTEM_SCHEDULED_SYNC", "Scheduled synchronization"),
    SYSTEM_DOCUMENT_STRATEGY("SYSTEM_DOCUMENT_STRATEGY", "Document processing strategy"),
    SYSTEM_EXTERNAL_SERVICE("SYSTEM_EXTERNAL_SERVICE", "External service"),
    SYSTEM_KNOWLEDGE_SETTING("SYSTEM_KNOWLEDGE_SETTING", "Knowledge settings"),
    SYSTEM_DOCUMENT("SYSTEM_DOCUMENT", "Document"),
    SYSTEM_WORKFLOW("SYSTEM_WORKFLOW", "Workflow"),
    SYSTEM_TAG("SYSTEM_TAG", "Tag"),
    SYSTEM_PROBLEM("SYSTEM_PROBLEM", "Problem"),
    SYSTEM_TERMBASE("SYSTEM_TERMBASE", "Termbase"),
    SYSTEM_HIT_TEST("SYSTEM_HIT_TEST", "Hit-Test"),
    SYSTEM_CHAT_USER("SYSTEM_CHAT_USER", "Dialogue users"),
    SYSTEM_OVERVIEW("SYSTEM_OVERVIEW", "Overview"),
    SYSTEM_ACCESS("SYSTEM_ACCESS", "Application Access"),
    SYSTEM_CHAT_LOG("SYSTEM_CHAT_LOG", "Conversation log"),
    CHAT("CHAT", "Chat"),
    ;

    private final String value;
    private final String label;

    Group(String value, String label) {
        this.value = value;
        this.label = label;
    }

    @Override
    public String toString() {
        return value;
    }
}
