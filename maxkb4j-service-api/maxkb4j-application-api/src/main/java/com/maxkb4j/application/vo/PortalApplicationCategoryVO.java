package com.maxkb4j.application.vo;

import lombok.Data;

/**
 * 门户应用分类页签，字段名与 MaxKB 保持一致。
 *
 * @author tarzan
 */
@Data
public class PortalApplicationCategoryVO {

    /**
     * 分类ID，「全部」页签为 null
     */
    private String id;

    private String name;

    /**
     * 该分类下当前用户可见的门户应用数量
     */
    private Integer total;
}
