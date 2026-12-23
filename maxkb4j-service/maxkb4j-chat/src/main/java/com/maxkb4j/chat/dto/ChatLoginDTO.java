package com.maxkb4j.chat.dto;

import lombok.Data;

/**
 * 对话用户本地登录请求。
 * <p>字段校验在服务端解密 {@code encryptedData} 之后进行，故此处不做注解校验。</p>
 *
 * @author tarzan
 */
@Data
public class ChatLoginDTO {

    private String username;

    private String password;

    private String captcha;

    /**
     * RSA 加密的整个登录报文 JSON，存在时以其解密结果为准。
     */
    private String encryptedData;

}
