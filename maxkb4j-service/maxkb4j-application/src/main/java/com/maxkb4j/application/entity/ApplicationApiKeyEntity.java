package com.maxkb4j.application.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;
import java.util.List;

/**
 * @author tarzan
 * @date 2025-01-02 09:01:12
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "application_api_key", autoResultMap = true)
public class ApplicationApiKeyEntity extends BaseEntity {
    private String secretKey;
    private Boolean isActive;
    private String applicationId;
    private String workspaceId;
    private String userId;
    private Boolean allowCrossDomain;
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> crossDomainList;
    private Date expireTime;
    private Boolean isPermanent;
    private String remark;
} 
