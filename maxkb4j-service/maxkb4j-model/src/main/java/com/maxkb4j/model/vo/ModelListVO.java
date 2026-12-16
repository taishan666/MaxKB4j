package com.maxkb4j.model.vo;

import com.alibaba.fastjson.JSONArray;
import lombok.Data;

@Data
public class ModelListVO {
    private String id;
    private String name;
    private String modelType;
    private String provider;
    private String status;
    private JSONArray modelParamsForm;
}
