package com.maxkb4j.system.dto;

import lombok.Data;

/**
 * 修改当前对话用户口令请求。
 * <p>字段校验在服务端解密 {@code encryptedData} 之后进行，故此处不做注解校验。</p>
 *
 * @author tarzan
 */
@Data
public class UserPasswordDTO {

    /**
     * 新口令
     */
    private String password;

    /**
     * 确认口令
     */
    private String rePassword;

    /**
     * RSA 加密的整个报文 JSON，存在时以其解密结果为准
     */
    private String encryptedData;

}
