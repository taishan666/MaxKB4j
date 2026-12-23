package com.maxkb4j.application.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;

/**
 * 门户历史会话摘要，字段名与 MaxKB 保持一致。
 *
 * @author tarzan
 */
@Data
public class PortalConversationVO {

    private String id;

    /**
     * 会话摘要（对应 application_chat.summary）
     */
    @JsonProperty("abstract")
    private String chatAbstract;

    @JsonProperty("create_time")
    private Date createTime;

    @JsonProperty("update_time")
    private Date updateTime;
}
