package com.maxkb4j.knowledge.dto;

import lombok.Data;

/**
 * 文档处理策略
 */
@Data
public class DocStrategy {

    private Split split;

    private Visual visual;

    private Index index;
}
