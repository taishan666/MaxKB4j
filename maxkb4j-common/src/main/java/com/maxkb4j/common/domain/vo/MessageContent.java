package com.maxkb4j.common.domain.vo;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Builder
@Data
public class MessageContent {
    private String id;
    private String type;
    private String status;
    private String content;
    private String name;
    private String arguments;
    private String chatId;
    private String chatRecordId;
    private NodeInfo nodeInfo;
    private ContentPosition position;

    /** 表单内容块专用字段，线格式沿用前端表单渲染器已解析的蛇形命名。 */
    private List<Map<String, Object>> formFieldList;
    private String formContentFormat;
    private Boolean isSubmit;
    private Map<String, Object> formData;

}
