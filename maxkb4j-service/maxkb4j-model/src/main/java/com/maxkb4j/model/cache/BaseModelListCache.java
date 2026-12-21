package com.maxkb4j.model.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.maxkb4j.common.util.MD5Util;
import com.maxkb4j.model.entity.ModelCredential;
import com.maxkb4j.model.vo.ModelInfo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 官方（基础）模型列表缓存：按「供应商 + 模型类型 + url + key」缓存，同一凭证只拉取一次官方模型列表。
 *
 * <p>缓存 key 的取值口径在「写缓存」和「读缓存」必须完全一致，因此统一由本类计算；
 * key 中含 apiKey，故先做 MD5 摘要，避免明文密钥进入缓存键与日志。</p>
 *
 * @author tarzan
 */
@Component
public class BaseModelListCache {

    /**
     * 缓存键前缀。
     */
    private static final String CACHE_KEY_PREFIX = "base_model_list:";

    /**
     * 缓存键各段分隔符。
     */
    private static final String CACHE_KEY_SEPARATOR = ":";

    private static final int INITIAL_CAPACITY = 16;

    private static final int MAXIMUM_SIZE = 1000;

    private final Cache<String, List<ModelInfo>> cache;

    public BaseModelListCache() {
        this(Caffeine.newBuilder()
                .initialCapacity(INITIAL_CAPACITY)
                .maximumSize(MAXIMUM_SIZE)
                .build());
    }

    public BaseModelListCache(Cache<String, List<ModelInfo>> cache) {
        this.cache = cache;
    }

    /**
     * 写入缓存，空列表不缓存。
     */
    public void put(String provider, String modelType, ModelCredential credential, List<ModelInfo> modelList) {
        if (modelList == null || modelList.isEmpty()) {
            return;
        }
        cache.put(buildKey(provider, modelType, credential), List.copyOf(modelList));
    }

    /**
     * 读取缓存，未命中返回空列表。
     */
    public List<ModelInfo> get(String provider, String modelType, ModelCredential credential) {
        List<ModelInfo> cached = cache.getIfPresent(buildKey(provider, modelType, credential));
        return cached == null ? List.of() : cached;
    }

    private String buildKey(String provider, String modelType, ModelCredential credential) {
        String url = credential == null ? StringUtils.EMPTY : StringUtils.defaultString(credential.getBaseUrl());
        String key = credential == null ? StringUtils.EMPTY : StringUtils.defaultString(credential.getApiKey());
        String raw = StringUtils.defaultString(provider) + CACHE_KEY_SEPARATOR
                + StringUtils.defaultString(modelType) + CACHE_KEY_SEPARATOR
                + url + CACHE_KEY_SEPARATOR
                + key;
        return CACHE_KEY_PREFIX + MD5Util.encrypt(raw);
    }
}
