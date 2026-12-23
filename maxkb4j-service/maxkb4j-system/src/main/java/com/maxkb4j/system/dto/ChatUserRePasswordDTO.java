package com.maxkb4j.system.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

/**
 * 对话用户重置口令请求体，对应 MaxKB 的 system/chat_user/&lt;user_id&gt;/re_password 接口。
 *
 * @author tarzan
 */
@Data
public class ChatUserRePasswordDTO {

    /**
     * 新口令
     */
    private String password;

    /**
     * 确认口令，兼容 MaxKB 的 re_password 字段
     */
    @JsonAlias("re_password")
    private String rePassword;

    /**
     * RSA 加密后的口令数据（可选），存在时以解密结果为准
     */
    private String encryptedData;

}
