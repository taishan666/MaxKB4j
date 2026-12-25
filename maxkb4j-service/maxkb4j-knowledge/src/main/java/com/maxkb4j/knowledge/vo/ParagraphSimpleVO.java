package com.maxkb4j.knowledge.vo;

import lombok.Data;

import java.util.List;

@Data
public class ParagraphSimpleVO {
    private String id;
    private String title;
    private String content;
    private List<String> chunks;
    private Boolean isActive;
}
