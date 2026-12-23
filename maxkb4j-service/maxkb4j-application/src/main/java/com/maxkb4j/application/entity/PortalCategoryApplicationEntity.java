package com.maxkb4j.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 门户分类与智能体的关联关系。
 *
 * @author tarzan
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "portal_category_application", autoResultMap = true)
public class PortalCategoryApplicationEntity extends BaseEntity {

    private String categoryId;

    private String applicationId;
}
