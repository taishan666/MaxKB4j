package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.system.dto.ChatUserApiKeyDTO;
import com.maxkb4j.system.entity.ChatUserApiKeyEntity;
import com.maxkb4j.system.mapper.ChatUserApiKeyMapper;
import com.maxkb4j.system.service.IChatUserApiKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * 对话用户 API Key 服务，对应 MaxKB 的 {@code ChatUserApiKeySerializer}。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ChatUserApiKeyServiceImpl extends ServiceImpl<ChatUserApiKeyMapper, ChatUserApiKeyEntity> implements IChatUserApiKeyService {

    /**
     * 秘钥前缀，与 MaxKB 的 {@code chat-} 前缀保持一致（对话用户 API Key 认证按该前缀识别）。
     */
    private static final String SECRET_KEY_PREFIX = "chat-";

    @Override
    public ChatUserApiKeyDTO getApiKey(String userId) {
        ChatUserApiKeyEntity entity = this.lambdaQuery()
                .eq(ChatUserApiKeyEntity::getUserId, userId)
                .last("limit 1")
                .one();
        if (entity == null) {
            // 用户还没有 API Key，直接调用生成逻辑
            return generateApiKey(userId);
        }
        return BeanUtil.copy(entity, ChatUserApiKeyDTO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChatUserApiKeyDTO generateApiKey(String userId) {
        // 一个用户只保留一个 key；每次生成都作废旧 key 并重新生成一个新的
        this.remove(Wrappers.<ChatUserApiKeyEntity>lambdaQuery().eq(ChatUserApiKeyEntity::getUserId, userId));
        ChatUserApiKeyEntity entity = new ChatUserApiKeyEntity();
        entity.setUserId(userId);
        entity.setSecretKey(generateSecretKey());
        entity.setIsActive(true);
        this.save(entity);
        return BeanUtil.copy(entity, ChatUserApiKeyDTO.class);
    }

    @Override
    public ChatUserApiKeyDTO getBySecretKey(String secretKey) {
        ChatUserApiKeyEntity entity = this.lambdaQuery()
                .eq(ChatUserApiKeyEntity::getSecretKey, secretKey)
                .last("limit 1")
                .one();
        return entity == null ? null : BeanUtil.copy(entity, ChatUserApiKeyDTO.class);
    }

    /**
     * 生成秘钥：{@code chat-} + UUID 字节的 MD5 十六进制串。
     */
    private String generateSecretKey() {
        UUID uuid = UUID.randomUUID();
        byte[] bytes = ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
        return SECRET_KEY_PREFIX + DigestUtils.md5DigestAsHex(bytes);
    }
}
