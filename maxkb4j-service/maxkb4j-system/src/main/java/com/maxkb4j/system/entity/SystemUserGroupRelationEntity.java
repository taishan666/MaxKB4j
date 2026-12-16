package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Data
@TableName(value = "system_user_group_relation", autoResultMap = true)
public class SystemUserGroupRelationEntity  {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String groupId;

    private String userId;

}
