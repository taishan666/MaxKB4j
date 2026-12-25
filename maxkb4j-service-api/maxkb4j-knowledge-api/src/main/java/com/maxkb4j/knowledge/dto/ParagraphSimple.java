package com.maxkb4j.knowledge.dto;

import com.alibaba.fastjson.JSONObject;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Builder
@Data
public class ParagraphSimple {
    private String title;
    private String content;
    private JSONObject meta;
    private List<String> chunks;
    private List<String> problemList;
}
