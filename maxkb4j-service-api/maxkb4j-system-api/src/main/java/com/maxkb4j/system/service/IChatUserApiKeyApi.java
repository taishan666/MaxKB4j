package com.maxkb4j.system.service;

import com.maxkb4j.system.dto.ChatUserApiKeyDTO;

/**
 * 对话用户 API Key，对应 MaxKB 的 {@code ChatUserApiKeyView}。
 *
 * @author tarzan
 */
public interface IChatUserApiKeyApi {

    /**
     * 获取对话用户的 API Key，用户还没有 API Key 时直接生成一个。
     *
     * @param userId 对话用户ID
     * @return API Key 信息
     */
    ChatUserApiKeyDTO getApiKey(String userId);

    /**
     * 生成对话用户的 API Key，作废该用户已有的 API Key。
     *
     * @param userId 对话用户ID
     * @return 新生成的 API Key 信息
     */
    ChatUserApiKeyDTO generateApiKey(String userId);

    /**
     * 按秘钥查询对话用户 API Key。
     *
     * @param secretKey 秘钥，形如 {@code chat-xxxxxxxx}
     * @return API Key 信息，不存在时返回 {@code null}
     */
    ChatUserApiKeyDTO getBySecretKey(String secretKey);
}
