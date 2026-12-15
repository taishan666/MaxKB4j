package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * @author tarzan
 * @date 2025-08-27 14:06:50
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "workspace_user_group_resource_permission", autoResultMap = true)
public class UserGroupResourcePermissionEntity extends BaseEntity {
    private String workspaceId;
    private String authTargetType;
    private String targetId;
    private String authType;
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> permissionList;
    private String userGroupId;

}
