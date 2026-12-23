package com.maxkb4j.system.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;

/**
 * 对话用户 API Key，对应 MaxKB 的 {@code ChatUserApiKeyModelSerializer}。
 * <p>字段名与 MaxKB 响应保持一致（下划线风格）。</p>
 *
 * @author tarzan
 */
@Data
public class ChatUserApiKeyDTO {

    private String id;

    /**
     * 秘钥，形如 {@code chat-xxxxxxxx}
     */
    @JsonProperty("secret_key")
    private String secretKey;

    /**
     * 是否开启
     */
    @JsonProperty("is_active")
    private Boolean isActive;

    @JsonProperty("create_time")
    private Date createTime;

    @JsonProperty("user_id")
    private String userId;

}
