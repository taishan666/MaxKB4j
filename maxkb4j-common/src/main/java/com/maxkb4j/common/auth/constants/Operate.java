package com.maxkb4j.common.auth.constants;

import lombok.Getter;

/**
 * 一个权限组的操作权限
 */
@Getter
public enum Operate {

    SELF("", ""),
    READ("READ", "Read"),
    EDIT("READ+EDIT", "Edit"),
    CREATE("READ+CREATE", "Create"),
    DELETE("READ+DELETE", "Delete"),
    /**
     * 使用权限
     */
    USE("USE", "Use"),
    IMPORT("READ+IMPORT", "Import"),
    EXPORT("READ+EXPORT", "Export"),
    PUBLISH("READ+PUBLISH", "Publish"),
    SYNC("READ+SYNC", "Sync"),
    GENERATE("READ+GENERATE", "Generate"),
    ADD_MEMBER("READ+ADD_MEMBER", "Add Member"),
    REMOVE_MEMBER("READ+REMOVE_MEMBER", "Remove Member"),
    VECTOR("READ+VECTOR", "Vector"),
    MIGRATE("READ+MIGRATE", "Migrate"),
    RELATE("READ+RELATE", "Relate"),
    USER_GROUP("READ+USER_GROUP", "Set User Group"),
    ANNOTATION("READ+ANNOTATION", "Annotation"),
    CLEAR_POLICY("READ+CLEAR_POLICY", "Clear Policy"),
    EMBED("READ+EMBED", "Embed third party"),
    ACCESS("READ+ACCESS", "Access restrictions"),
    DISPLAY("READ+DISPLAY", "Display Settings"),
    API_KEY("READ+API_KEY", "API KEY"),
    PUBLIC_ACCESS("READ+PUBLIC_ACCESS", "Public access link"),
    BACKEND_API_ACCESS("READ+BACKEND_API_ACCESS", "Backend API access"),
    Q_WEIXIN("READ+Q_WEIXIN", "Enterprise WeiXin"),
    FEISHU("READ+FEISHU", "Feishu"),
    DD("READ+DD", "Dingding"),
    WEIXIN_PUBLIC_ACCOUNT("READ+WEIXIN_PUBLIC_ACCOUNT", "Weixin Public Account"),
    SLACK("READ+SLACK", "Slack"),
    ADD_KNOWLEDGE("READ+ADD_KNOWLEDGE", "Add to Knowledge Base"),
    TO_CHAT("READ+TO_CHAT", "To Chat"),
    SETTING("READ+SETTING", "Setting"),
    DOWNLOAD("READ+DOWNLOAD", "Download Original Document"),
    COPY("READ+COPY", "Copy"),
    AUTH("READ+AUTH", "resource authorization"),
    TAG("READ+TAG", "Tag Setting"),
    REPLACE("READ+REPLACE", "Replace Original Document"),
    UPDATE("READ+UPDATE", "Update License"),
    RELATE_VIEW("READ+RELATE_VIEW", "View related resources"),
    RECORD("READ+RECORD", "Read execute record"),
    TRIGGER_READ("READ+TRIGGER_READ", "Read Trigger"),
    TRIGGER_EDIT("READ+TRIGGER_EDIT", "Edit Trigger"),
    TRIGGER_CREATE("READ+TRIGGER_CREATE", "Create Trigger"),
    TRIGGER_DELETE("READ+TRIGGER_DELETE", "Delete Trigger"),
    BATCH_DELETE("READ+BATCH_DELETE", "Batch delete"),
    MOVE("READ+MOVE", "Move"),
    BATCH_MOVE("READ+BATCH_MOVE", "Batch move"),
    TOKEN("READ+TOKEN", "Token Index"),
    TO_WORKSPACE("READ+TO_WORKSPACE", "Authorize to Workspace"),
    SET_ROLE("READ+SET_ROLE", "Set Role"),
    MCP_CONFIG("READ+MCP_CONFIG", "MCP service configuration"),
    EXPORT_SKILLS("READ+EXPORT_SKILLS", "Export skills"),
    QUOTA_SETTING("READ+QUOTA_SETTING", "Quota Setting"),

    ABOUT("READ", "About"),
    LICENSE("READ+UPDATE", "Update License"),
    SWITCH_LANGUAGE("READ+EDIT", "Switch Language"),
    CHANGE_PASSWORD("READ+CREATE", "Change Password"),
    SYSTEM_API_KEY("READ+DELETE", "System API Key"),
    PORTAL("READ+PORTAL", "Portal"),
    PORTAL_UP("READ+PORTAL_UP", "Publish to Portal"),
    PORTAL_DOWN("READ+PORTAL_DOWN", "Unpublish from Portal"),

    ANNOTATION_AUTH("ANNOTATION", "Annotation"),
    PASSWORD("PASSWORD", "Password verification"),
    LOCAL("LOCAL", "Account login"),
    CAS("CAS", "CAS"),
    DINGTALK("DINGTALK", "dingtalk"),
    WECOM("WECOM", "WeCom"),
    LARK("LARK", "lark"),
    OIDC("OIDC", "OIDC"),
    LDAP("LDAP", "LDAP"),
    OAUTH2("OAUTH2", "OAUTH2"),
    ;

    private final String value;
    private final String label;

    Operate(String value, String label) {
        this.value = value;
        this.label = label;
    }

    @Override
    public String toString() {
        return value;
    }
}
