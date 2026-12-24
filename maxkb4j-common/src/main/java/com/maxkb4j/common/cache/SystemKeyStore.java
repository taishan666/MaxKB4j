package com.maxkb4j.common.cache;

/**
 * 系统设置缓存存储抽象。
 *
 * <p>实现为 system 模块的 {@code SystemSettingCacheService} Bean，各消费方通过构造函数注入使用。</p>
 */
public interface SystemKeyStore {

    void putKey(SystemKey value);

    SystemKey getKey();


    /**
     * 获取加密后的私钥 PEM，未初始化时返回 null。
     */
    default String getPrivateKey() {
        SystemKey setting = getKey();
        return setting == null ? null : setting.encryptedPrivateKeyPem();
    }

    /**
     * 获取公钥 PEM，未初始化时返回 null。
     */
    default String getPublicKey() {
        SystemKey setting = getKey();
        return setting == null ? null : setting.publicKeyPem();
    }
}
