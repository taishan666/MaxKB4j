package com.maxkb4j.knowledge.dto;

import lombok.Data;

/**
 * 图片处理策略
 */
@Data
public class Visual {

    private Boolean enabled;

    /**
     * 处理方式，如 model
     */
    private String strategy;

    private String modelId;

    private String toolId;
}
