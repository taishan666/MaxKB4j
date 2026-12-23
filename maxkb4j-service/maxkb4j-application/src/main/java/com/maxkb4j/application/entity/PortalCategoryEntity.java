package com.maxkb4j.application.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 门户一级分类。
 *
 * @author tarzan
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "portal_category", autoResultMap = true)
public class PortalCategoryEntity extends BaseEntity {

    private String name;

    /**
     * 排序，值越小越靠前
     */
    private Integer sortOrder;
}
