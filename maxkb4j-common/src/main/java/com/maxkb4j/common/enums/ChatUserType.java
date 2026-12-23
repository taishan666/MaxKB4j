package com.maxkb4j.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum ChatUserType {

    /* 匿名用户 */
    ANONYMOUS_USER("ANONYMOUS_USER", "匿名用户"),
    /* 对话用户 */
    CHAT_USER("CHAT_USER", "对话用户"),
    /* 系统用户 */
    SYSTEM_USER("CHAT_USER", "系统用户"),
    /*平台用户*/
    PLATFORM_USER("PLATFORM_USER", "平台用户"),
    /*系统API_KEY*/
    SYSTEM_API_KEY("SYSTEM_API_KEY", "系统API_KEY"),
    /* 应用API_KEY*/
    APPLICATION_API_KEY("APPLICATION_API_KEY", "应用API_KEY");

    private final String key;
    private final String name;

    public static ChatUserType fromKey(String key) {
        if (key == null) {
            return ChatUserType.ANONYMOUS_USER;
        }
        for (ChatUserType value : values()) {
            if (value.key.equals(key)) {
                return value;
            }
        }
        return ChatUserType.ANONYMOUS_USER;
    }
}
