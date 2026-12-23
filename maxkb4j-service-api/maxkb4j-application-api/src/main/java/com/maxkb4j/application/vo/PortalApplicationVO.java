package com.maxkb4j.application.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 门户已上架应用，字段名与 MaxKB 保持一致。
 *
 * @author tarzan
 */
@Data
public class PortalApplicationVO {

    private String id;

    private String name;

    private String desc;

    private String icon;

    private String type;

    @JsonProperty("dialogue_number")
    private Integer dialogueNumber;

    private String prologue;

    @JsonProperty("is_publish")
    private Boolean isPublish;

    @JsonProperty("is_portal")
    private Boolean isPortal;
}
