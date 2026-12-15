package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Builder;
import lombok.Data;

@Builder
@Data
@TableName(value = "user_group_relation",autoResultMap = true)
public class UserGroupRelationEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String groupId;
    private String userId;
}
