package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 对话用户 API Key，对应 MaxKB 的 {@code ChatUserApiKey} 模型。
 *
 * @author tarzan
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "chat_user_api_key", autoResultMap = true)
public class ChatUserApiKeyEntity extends BaseEntity {

    /**
     * 对话用户ID
     */
    private String userId;

    /**
     * 秘钥，形如 {@code chat-xxxxxxxx}
     */
    private String secretKey;

    /**
     * 是否开启
     */
    private Boolean isActive;

}
