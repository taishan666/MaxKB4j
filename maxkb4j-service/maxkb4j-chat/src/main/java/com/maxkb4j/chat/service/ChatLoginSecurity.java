package com.maxkb4j.chat.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.LoginException;
import com.wf.captcha.SpecCaptcha;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 对话端登录安全策略：验证码、失败计数与账号锁定。
 *
 * <p>与 Python 版保持一致的语义：失败次数达到 {@link #MAX_ATTEMPTS_BEFORE_CAPTCHA} 后才要求验证码；
 * 连续失败达到 {@link #FAILED_ATTEMPTS_BEFORE_LOCK} 次锁定 {@link #LOCK_MINUTES} 分钟；
 * 验证码一次性消费，校验失败不计入失败次数。</p>
 *
 * <p>内存实现，多实例部署时各节点独立计数（防护效果减弱但不影响正确性），
 * 集群化部署时应替换为 Redis 等共享存储。</p>
 *
 * @author tarzan
 */
@Component
public class ChatLoginSecurity {

    /**
     * 触发验证码前的失败次数阈值。
     */
    private static final int MAX_ATTEMPTS_BEFORE_CAPTCHA = 1;

    /**
     * 锁定前允许的最大连续失败次数。
     */
    private static final int FAILED_ATTEMPTS_BEFORE_LOCK = 5;

    /**
     * 锁定时长（分钟）。
     */
    private static final int LOCK_MINUTES = 10;

    /**
     * 失败计数窗口（分钟）。
     */
    private static final int FAILURE_WINDOW_MINUTES = 10;

    /**
     * 验证码有效期（秒）。
     */
    private static final long CAPTCHA_TTL_SECONDS = 300;

    private static final long MAXIMUM_SIZE = 10_000;

    private final Cache<String, AtomicInteger> failures = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_SIZE)
            .expireAfterWrite(FAILURE_WINDOW_MINUTES, TimeUnit.MINUTES)
            .build();

    private final Cache<String, Boolean> locks = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_SIZE)
            .expireAfterWrite(LOCK_MINUTES, TimeUnit.MINUTES)
            .build();

    private final Cache<String, String> captchas = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_SIZE)
            .expireAfterWrite(CAPTCHA_TTL_SECONDS, TimeUnit.SECONDS)
            .build();

    /**
     * 当前失败次数是否已需要验证码。
     *
     * @param key 策略键（作用域 + 用户名）
     */
    public boolean needCaptcha(String key) {
        AtomicInteger count = failures.getIfPresent(key);
        return count != null && count.get() >= MAX_ATTEMPTS_BEFORE_CAPTCHA;
    }

    /**
     * 处于锁定状态时抛出异常。
     *
     * @param key 策略键（作用域 + 用户名）
     */
    public void checkLocked(String key) {
        if (locks.getIfPresent(key) != null) {
            throw new ApiException("login.locked", LOCK_MINUTES);
        }
    }

    /**
     * 校验并一次性消费验证码；验证码错误不计入失败次数。
     *
     * @param key     策略键（作用域 + 用户名）
     * @param captcha 用户提交的验证码
     */
    public void validateCaptcha(String key, String captcha) {
        if (StringUtils.isBlank(captcha)) {
            throw new LoginException("login.captcha.required");
        }
        String cached = captchas.asMap().remove(key);
        if (cached == null) {
            throw new LoginException("login.captcha.expired");
        }
        if (!cached.equalsIgnoreCase(captcha)) {
            throw new LoginException("login.captcha.error");
        }
    }

    /**
     * 按需生成验证码，未达到触发阈值时返回空串（前端据此不展示验证码）。
     *
     * @param key 策略键（作用域 + 用户名）
     * @return base64 图片（data URI），无需验证码时为空串
     */
    public String generateCaptcha(String key) {
        if (!needCaptcha(key)) {
            return "";
        }
        SpecCaptcha specCaptcha = new SpecCaptcha(130, 48, 4);
        captchas.put(key, specCaptcha.text().toLowerCase());
        return "data:image/png;base64," + specCaptcha.toBase64();
    }

    /**
     * 记录一次口令认证失败，达到阈值时锁定。
     *
     * @param key 策略键（作用域 + 用户名）
     */
    public void recordFailure(String key) {
        int count = failures.get(key, k -> new AtomicInteger(0)).incrementAndGet();
        if (count >= FAILED_ATTEMPTS_BEFORE_LOCK) {
            locks.put(key, Boolean.TRUE);
            failures.invalidate(key);
        }
    }

    /**
     * 登录成功后清除失败计数、锁定与验证码。
     *
     * @param key 策略键（作用域 + 用户名）
     */
    public void clear(String key) {
        failures.invalidate(key);
        locks.invalidate(key);
        captchas.invalidate(key);
    }

}
