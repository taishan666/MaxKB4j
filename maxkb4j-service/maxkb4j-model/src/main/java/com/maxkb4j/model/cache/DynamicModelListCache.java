package com.maxkb4j.model.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.maxkb4j.model.vo.ModelInfo;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 供应商实时（动态）模型列表缓存。
 *
 * <p>成功结果短时缓存，避免同一凭证反复请求官方 {@code /models} 接口；
 * 查询失败/为空的结果单独短期缓存，避免对不可达地址持续重试。</p>
 *
 * @author tarzan
 */
@Component
public class DynamicModelListCache {

    private static final int MAXIMUM_SIZE = 512;

    /**
     * 成功结果缓存时间（分钟）。
     */
    private static final int SUCCESS_EXPIRE_MINUTES = 5;

    /**
     * 失败标记缓存时间（分钟）。
     */
    private static final int FAILED_EXPIRE_MINUTES = 10;

    private final Cache<String, List<ModelInfo>> successCache;

    private final Cache<String, Boolean> failedCache;

    public DynamicModelListCache() {
        this(Caffeine.newBuilder()
                        .maximumSize(MAXIMUM_SIZE)
                        .expireAfterWrite(SUCCESS_EXPIRE_MINUTES, TimeUnit.MINUTES)
                        .build(),
                Caffeine.newBuilder()
                        .maximumSize(MAXIMUM_SIZE)
                        .expireAfterWrite(FAILED_EXPIRE_MINUTES, TimeUnit.MINUTES)
                        .build());
    }

    public DynamicModelListCache(Cache<String, List<ModelInfo>> successCache, Cache<String, Boolean> failedCache) {
        this.successCache = successCache;
        this.failedCache = failedCache;
    }

    /**
     * 读取成功缓存，未命中返回 null。
     */
    public List<ModelInfo> get(String key) {
        return successCache.getIfPresent(key);
    }

    public void put(String key, List<ModelInfo> modelList) {
        successCache.put(key, List.copyOf(modelList));
    }

    /**
     * 该 key 是否处于「近期查询失败」状态。
     */
    public boolean isFailed(String key) {
        return Boolean.TRUE.equals(failedCache.getIfPresent(key));
    }

    public void markFailed(String key) {
        failedCache.put(key, Boolean.TRUE);
    }
}
