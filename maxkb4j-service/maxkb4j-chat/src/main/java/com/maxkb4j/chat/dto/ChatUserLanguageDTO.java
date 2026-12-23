package com.maxkb4j.chat.dto;

import lombok.Data;

/**
 * 切换当前对话用户语言请求。
 *
 * @author tarzan
 */
@Data
public class ChatUserLanguageDTO {

    /**
     * 目标语言，如 zh-CN / en-US
     */
    private String language;

}
