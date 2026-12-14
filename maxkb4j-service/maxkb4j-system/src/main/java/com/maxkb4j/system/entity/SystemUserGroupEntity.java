package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "system_user_group", autoResultMap = true)
public class SystemUserGroupEntity extends BaseEntity {

    private String name;

    private String workspaceId;

}
