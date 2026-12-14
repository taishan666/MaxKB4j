package com.maxkb4j.common.auth.constants;

import lombok.Getter;

/**
 * 一级目录（最顶层分类），用于在 parent_group 之上再加一层分类
 */
@Getter
public enum Category {

    // 概览
    HOME("HOME", "Home page"),
    // 身份与权限
    IAM("IAM", "IAM"),
    // 资源管理
    RESOURCE("RESOURCE", "Resource"),
    // 共享资源
    SHARED("SHARED", "Shared"),
    // 对话客户端
    CHAT_CLIENT("CHAT_CLIENT", "Chat Client"),
    // 操作日志
    OPERATION_LOG("OPERATION_LOG", "Operation Log"),
    // 系统设置
    SYSTEM_SETTING("SYSTEM_SETTING", "System Setting"),
    // 工作空间
    WORKSPACE("WORKSPACE", "Workspace"),
    // 其他
    OTHER("OTHER", "Other"),
    ;

    private final String value;
    private final String label;

    Category(String value, String label) {
        this.value = value;
        this.label = label;
    }

    @Override
    public String toString() {
        return value;
    }
}
