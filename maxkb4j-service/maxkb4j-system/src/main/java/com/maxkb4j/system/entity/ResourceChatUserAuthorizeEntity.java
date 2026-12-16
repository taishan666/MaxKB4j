package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName(value = "resource_chat_user_authorize", autoResultMap = true)
public class ResourceChatUserAuthorizeEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String workspaceId;

    private String resourceId;

    private String resourceType;

    private Boolean isAuth;

    private String userId;

    private String userGroupId;
}
