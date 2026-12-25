package com.maxkb4j.knowledge.dto;

import com.alibaba.fastjson.JSONObject;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@Data
public class DocumentSimple {
    private String id;
    private String name;
    private JSONObject meta;

}
