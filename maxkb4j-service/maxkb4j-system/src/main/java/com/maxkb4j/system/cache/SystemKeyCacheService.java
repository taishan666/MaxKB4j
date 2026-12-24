package com.maxkb4j.system.cache;

import com.maxkb4j.common.cache.SystemKey;
import com.maxkb4j.common.cache.SystemKeyStore;
import com.maxkb4j.common.enums.SettingType;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统设置缓存 Bean 化实现。
 * <p>进程内 {@link ConcurrentHashMap} 存储，启动时由 StartedListener 加载系统设置；
 * 各消费方通过构造函数注入 {@link SystemKeyStore} 使用。</p>
 */
@Service
public class SystemKeyCacheService implements SystemKeyStore {

    private final Map<Integer, SystemKey> cache = new ConcurrentHashMap<>();

    @Override
    public void putKey(SystemKey value) {
        cache.put(SettingType.KEY.getType(), value);
    }

    @Override
    public SystemKey getKey() {
        return cache.get(SettingType.KEY.getType());
    }
}
