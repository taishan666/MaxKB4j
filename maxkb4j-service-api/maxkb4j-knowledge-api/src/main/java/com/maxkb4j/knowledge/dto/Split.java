package com.maxkb4j.knowledge.dto;

import lombok.Data;

import java.util.List;

/**
 * 切分策略
 */
@Data
public class Split {

    /**
     * 切分模式，如 smart
     */
    private String mode;

    /**
     * 段落最大长度
     */
    private Integer limit;

    /**
     * 子段落长度
     */
    private Integer childLength;

    /**
     * 是否自动清洗文本
     */
    private Boolean autoClean;

    /**
     * 自定义切分标识
     */
    private List<String> patterns;
}
