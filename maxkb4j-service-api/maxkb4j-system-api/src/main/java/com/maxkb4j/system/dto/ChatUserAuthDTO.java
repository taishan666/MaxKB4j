package com.maxkb4j.system.dto;

import lombok.Data;

/**
 * 对话用户认证信息。
 * <p>仅承载签发令牌与身份校验所需的信息，不含口令哈希。</p>
 *
 * @author tarzan
 */
@Data
public class ChatUserAuthDTO {

    private String id;

    private String username;

    private String nickname;

    private Boolean isActive;

    private String source;

}
