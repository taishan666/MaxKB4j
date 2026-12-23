package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "chat_user",autoResultMap = true)
public class ChatUserEntity extends BaseEntity {

    private String email;

    private String phone;

    private String nickname;

    private String username;

    private String password;

    private Boolean isActive;

    private String source;

    /**
     * 用户语言偏好（如 zh-CN / en-US）
     */
    private String language;

}
