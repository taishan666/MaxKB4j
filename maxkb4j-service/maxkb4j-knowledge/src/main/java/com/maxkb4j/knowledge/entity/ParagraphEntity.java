package com.maxkb4j.knowledge.entity;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.common.typehandler.JSONBTypeHandler;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;
import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-27 11:13:27
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "paragraph", autoResultMap = true)
public class ParagraphEntity extends BaseEntity {
    private String title;
    private String content;
    private String status;
    private Integer hitNum;
    private Date lastHitTime;
    private Boolean isActive;
    private String knowledgeId;
    private String documentId;
    private Integer position;
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> chunks;
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject statusMeta;

}
