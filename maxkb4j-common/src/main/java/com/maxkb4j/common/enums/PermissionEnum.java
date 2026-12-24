package com.maxkb4j.common.enums;

import com.maxkb4j.common.constant.*;
import lombok.Getter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
public enum PermissionEnum {


    APPLICATION_CREATE(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.CREATE,1, Permission.MANAGE),
    APPLICATION_EDIT(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.EDIT,2, Permission.MANAGE),
    APPLICATION_DELETE(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.DELETE,3, Permission.MANAGE),
    APPLICATION_BATCH_DELETE(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.BATCH_DELETE,4, Permission.MANAGE),
    APPLICATION_READ(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.READ,5, Permission.VIEW),
    APPLICATION_EXPORT(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.EXPORT,6, Permission.MANAGE),
    APPLICATION_IMPORT(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.IMPORT, 7,Permission.MANAGE),
    APPLICATION_RELATE_RESOURCE_VIEW(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.RELATE_VIEW, 8,Permission.MANAGE),
    APPLICATION_OVERVIEW_PUBLIC_ACCESS(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.PUBLIC_ACCESS,9, Permission.MANAGE),
    APPLICATION_OVERVIEW_ACCESS(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.ACCESS, 10,Permission.MANAGE),
    APPLICATION_OVERVIEW_EMBED(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.EMBED, 11,Permission.MANAGE),
    APPLICATION_OVERVIEW_API_KEY(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.API_KEY, 12,Permission.MANAGE),
    APPLICATION_OVERVIEW_DISPLAY(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.DISPLAY,13, Permission.MANAGE),
    APPLICATION_OVERVIEW_READ(ResourceType.APPLICATION, ResourceGroup.APPLICATION_OVERVIEW, Operate.READ,14,Permission.VIEW),

    APPLICATION_CHAT_LOG_ADD_KNOWLEDGE(ResourceType.APPLICATION, ResourceGroup.APPLICATION_CHAT_LOG, Operate.ADD_KNOWLEDGE,15, Permission.MANAGE),
    APPLICATION_CHAT_LOG_CLEAR_POLICY(ResourceType.APPLICATION, ResourceGroup.APPLICATION_CHAT_LOG, Operate.CLEAR_POLICY, 16,Permission.MANAGE),
    APPLICATION_CHAT_LOG_ANNOTATION(ResourceType.APPLICATION, ResourceGroup.APPLICATION_CHAT_LOG, Operate.ANNOTATION, 17,Permission.MANAGE),
    APPLICATION_CHAT_LOG_EXPORT(ResourceType.APPLICATION, ResourceGroup.APPLICATION_CHAT_LOG, Operate.EXPORT,18, Permission.MANAGE),
    APPLICATION_CHAT_LOG_READ(ResourceType.APPLICATION, ResourceGroup.APPLICATION_CHAT_LOG, Operate.READ, 19,Permission.VIEW),
    // 应用接入
    APPLICATION_ACCESS_READ(ResourceType.APPLICATION, ResourceGroup.APPLICATION_ACCESS,  Operate.READ, 20,Permission.VIEW),
    APPLICATION_ACCESS_EDIT(ResourceType.APPLICATION,  ResourceGroup.APPLICATION_ACCESS,  Operate.EDIT,21, Permission.MANAGE),

    APPLICATION_TRIGGER_READ(ResourceType.APPLICATION, ResourceGroup.APPLICATION,  Operate.TRIGGER_READ, 22,Permission.MANAGE),
    APPLICATION_TRIGGER_CREATE(ResourceType.APPLICATION,  ResourceGroup.APPLICATION,  Operate.TRIGGER_CREATE,23, Permission.MANAGE),
    APPLICATION_TRIGGER_EDIT(ResourceType.APPLICATION, ResourceGroup.APPLICATION,  Operate.TRIGGER_EDIT, 24,Permission.MANAGE),
    APPLICATION_TRIGGER_DELETE(ResourceType.APPLICATION,  ResourceGroup.APPLICATION,  Operate.TRIGGER_DELETE, 25,Permission.MANAGE),

    KNOWLEDGE_CREATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.CREATE, 26,Permission.MANAGE),
    KNOWLEDGE_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.EDIT, 27,Permission.MANAGE),
    KNOWLEDGE_DELETE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.DELETE, 28,Permission.MANAGE),
    KNOWLEDGE_BATCH_DELETE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.BATCH_DELETE, 29,Permission.MANAGE),
    KNOWLEDGE_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.READ, 30,Permission.VIEW),
    KNOWLEDGE_EXPORT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.EXPORT, 31,Permission.MANAGE),
    KNOWLEDGE_VECTOR(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.VECTOR, 32,Permission.MANAGE),
    KNOWLEDGE_GENERATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.GENERATE, 33,Permission.MANAGE),
    KNOWLEDGE_SYNC(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.SYNC, 34,Permission.MANAGE),
    KNOWLEDGE_HIT_TEST_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_HIT_TEST, Operate.READ, 35,Permission.VIEW),
    KNOWLEDGE_RELATE_RESOURCE_VIEW(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.RELATE_VIEW, 36,Permission.MANAGE),
    KNOWLEDGE_WORKFLOW_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_WORKFLOW, Operate.READ, 37,Permission.VIEW),
    KNOWLEDGE_WORKFLOW_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_WORKFLOW,  Operate.EDIT, 38,Permission.MANAGE),

    KNOWLEDGE_EXTERNAL_SERVICE_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_EXTERNAL_SERVICE, Operate.READ, 78, Permission.VIEW),
    KNOWLEDGE_EXTERNAL_SERVICE_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_EXTERNAL_SERVICE, Operate.EDIT, 79, Permission.MANAGE),

    KNOWLEDGE_MCP_CONFIG(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE, Operate.MCP_CONFIG, 84, Permission.VIEW),

    KNOWLEDGE_SCHEDULED_SYNC_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_SCHEDULED_SYNC, Operate.READ, 80, Permission.VIEW),
    KNOWLEDGE_SCHEDULED_SYNC_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_SCHEDULED_SYNC, Operate.EDIT, 81, Permission.MANAGE),

    KNOWLEDGE_DOCUMENT_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.READ, 39,Permission.VIEW),
    KNOWLEDGE_DOCUMENT_CREATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.CREATE,40, Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.EDIT, 41,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_DELETE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.DELETE, 42,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_VECTOR(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.VECTOR, 43,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_GENERATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.GENERATE, 44,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_SYNC(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.SYNC, 45,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_MIGRATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.MIGRATE, 46,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_DOWNLOAD(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.DOWNLOAD, 47,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_REPLACE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.REPLACE, 48,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_EXPORT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.EXPORT, 49,Permission.MANAGE),
    KNOWLEDGE_DOCUMENT_TAG(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_DOCUMENT, Operate.TAG, 50,Permission.MANAGE),

    KNOWLEDGE_PROBLEM_CREATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_PROBLEM, Operate.CREATE, 51,Permission.MANAGE),
    KNOWLEDGE_PROBLEM_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_PROBLEM, Operate.EDIT, 52,Permission.MANAGE),
    KNOWLEDGE_PROBLEM_DELETE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_PROBLEM, Operate.DELETE, 53,Permission.MANAGE),
    KNOWLEDGE_PROBLEM_RELATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_PROBLEM, Operate.RELATE, 54,Permission.MANAGE),
    KNOWLEDGE_PROBLEM_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_PROBLEM, Operate.READ, 55,Permission.VIEW),

    KNOWLEDGE_TAG_READ(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_TAG, Operate.READ, 56,Permission.VIEW),
    KNOWLEDGE_TAG_CREATE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_TAG, Operate.CREATE, 57,Permission.MANAGE),
    KNOWLEDGE_TAG_EDIT(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_TAG, Operate.EDIT, 58,Permission.MANAGE),
    KNOWLEDGE_TAG_DELETE(ResourceType.KNOWLEDGE, ResourceGroup.KNOWLEDGE_TAG, Operate.DELETE, 59,Permission.MANAGE),

    TOOL_READ(ResourceType.TOOL, ResourceGroup.TOOL,Operate.READ, 60,Permission.VIEW),
    TOOL_CREATE(ResourceType.TOOL, ResourceGroup.TOOL, Operate.CREATE, 61,Permission.MANAGE),
    TOOL_DEBUG(ResourceType.TOOL, ResourceGroup.TOOL,Operate.DEBUG, 62,Permission.MANAGE),
    TOOL_EDIT(ResourceType.TOOL, ResourceGroup.TOOL,Operate.EDIT, 63,Permission.MANAGE),
    TOOL_DELETE(ResourceType.TOOL, ResourceGroup.TOOL,Operate.DELETE, 64,Permission.MANAGE),
    TOOL_BATCH_DELETE(ResourceType.TOOL, ResourceGroup.TOOL,Operate.BATCH_DELETE, 65,Permission.MANAGE),
    TOOL_IMPORT(ResourceType.TOOL, ResourceGroup.TOOL,Operate.IMPORT, 66,Permission.MANAGE),
    TOOL_EXPORT(ResourceType.TOOL, ResourceGroup.TOOL,Operate.EXPORT, 67,Permission.MANAGE),
    TOOL_RELATE_RESOURCE_VIEW(ResourceType.TOOL, ResourceGroup.TOOL, Operate.RELATE_VIEW, 68,Permission.MANAGE),

    TOOL_TRIGGER_READ(ResourceType.TOOL, ResourceGroup.TOOL,  Operate.TRIGGER_READ, 69,Permission.MANAGE),
    TOOL_TRIGGER_CREATE(ResourceType.TOOL,  ResourceGroup.TOOL,  Operate.TRIGGER_CREATE,70, Permission.MANAGE),
    TOOL_TRIGGER_EDIT(ResourceType.TOOL, ResourceGroup.TOOL,  Operate.TRIGGER_EDIT, 71,Permission.MANAGE),
    TOOL_TRIGGER_DELETE(ResourceType.TOOL,  ResourceGroup.TOOL,  Operate.TRIGGER_DELETE, 72,Permission.MANAGE),

    MODEL_READ(ResourceType.MODEL, ResourceGroup.MODEL, Operate.READ, 73,Permission.VIEW),
    MODEL_CREATE(ResourceType.MODEL, ResourceGroup.MODEL, Operate.CREATE, 74,Permission.MANAGE),
    MODEL_EDIT(ResourceType.MODEL, ResourceGroup.MODEL, Operate.EDIT, 75,Permission.MANAGE),
    MODEL_DELETE(ResourceType.MODEL, ResourceGroup.MODEL, Operate.DELETE, 76,Permission.MANAGE),
    MODEL_RELATE_RESOURCE_VIEW(ResourceType.MODEL, ResourceGroup.MODEL, Operate.RELATE_VIEW, 77,Permission.MANAGE),

    APPLICATION_PORTAL_UP(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.PORTAL_UP, 82, Permission.MANAGE),
    APPLICATION_PORTAL_DOWN(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.PORTAL_DOWN, 83, Permission.MANAGE),
    APPLICATION_EXPORT_SKILLS(ResourceType.APPLICATION, ResourceGroup.APPLICATION, Operate.EXPORT_SKILLS, 40, Permission.MANAGE),
    ;

    /**
     * 按资源类型分组的权限枚举索引，类加载时构建一次，避免每次权限解析都遍历全部枚举。
     */
    private static final Map<String, List<PermissionEnum>> PERMISSIONS_BY_RESOURCE_TYPE =
            Arrays.stream(values()).collect(Collectors.groupingBy(PermissionEnum::getResourceType));
    private final String resourceType;
    private final String resourceGroup;
    private final String operate;
    private final int bitIndex;
    private final String permission;


    PermissionEnum(String resourceType, String resourceGroup, String operate,int bitIndex, String permission) {
        this.resourceType = resourceType;
        this.resourceGroup = resourceGroup;
        this.operate = operate;
        this.bitIndex=bitIndex;
        this.permission = permission;
    }

    PermissionEnum(String resourceType, String resourceGroup, String operate, String permission) {
        this.resourceType = resourceType;
        this.resourceGroup = resourceGroup;
        this.operate = operate;
        this.bitIndex=0;
        this.permission = permission;
    }

    private static List<PermissionEnum> getPermissions(String resourceType) {
        return PERMISSIONS_BY_RESOURCE_TYPE.getOrDefault(resourceType, List.of());
    }

    public static List<PermissionEnum> getPermissions(String resourceType, List<String> permissionList) {
        if (permissionList == null || permissionList.isEmpty()) {
            return List.of();
        }
        Set<String> grantedPermissions = new HashSet<>(permissionList);
        return getPermissions(resourceType).stream()
                .filter(e -> grantedPermissions.contains(e.getPermission()))
                .toList();
    }

    public String getResourcePerm() {
        return resourceGroup + ":" + operate + ":/WORKSPACE/" + AppConst.DEFAULT_ID;
    }

    public String getResourcePermKey(String targetId) {
        return resourceGroup + ":w:" + AppConst.DEFAULT_ID + ":r:" + targetId;
    }

    public long bit() {
        return 1L << bitIndex;
    }

}


