package com.maxkb4j.system.entity;


import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.common.typehandler.JSONBTypeHandler;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "portal", autoResultMap = true)
public class PortalEntity extends BaseEntity {
    private String name;
    private String description;
    private String logo;
    private Boolean enablePublicAccess;
    private Boolean enableApi;
    private Boolean enableAgentMcpService;
    private Boolean enableKnowledgeBaseApi;
    private Boolean enableCors;
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> crossDomainList;
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject authConfig;

}
