package com.maxkb4j.system.security;

import cn.dev33.satoken.secure.SaSecureUtil;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 回归测试：口令哈希服务的 BCrypt 写入与双格式（BCrypt / 旧版 MD5）校验。
 */
class PasswordHasherTest {

    private final PasswordHelper passwordHelper = new PasswordHelper();

    @Test
    void encode_producesBcryptHash() {
        String hash = passwordHelper.encode("secret123");
        assertThat(hash).startsWith("$2");
        assertThat(passwordHelper.isLegacyHash(hash)).isFalse();
    }

    @Test
    void encode_isSalted_resultsDiffer() {
        assertThat(passwordHelper.encode("secret123"))
                .isNotEqualTo(passwordHelper.encode("secret123"));
    }

    @Test
    void matches_bcryptHash() {
        String hash = passwordHelper.encode("secret123");
        assertThat(passwordHelper.matches("secret123", hash)).isTrue();
        assertThat(passwordHelper.matches("wrong-password", hash)).isFalse();
    }

    @Test
    void matches_legacyMd5Hash() {
        String legacy = SaSecureUtil.md5("secret123");
        assertThat(passwordHelper.isLegacyHash(legacy)).isTrue();
        assertThat(passwordHelper.matches("secret123", legacy)).isTrue();
        assertThat(passwordHelper.matches("wrong-password", legacy)).isFalse();
    }

    @Test
    void matches_nullAndBlankStoredHashNeverMatch() {
        assertThat(passwordHelper.matches("secret", null)).isFalse();
        assertThat(passwordHelper.matches("secret", "")).isFalse();
        assertThat(passwordHelper.matches(null, passwordHelper.encode("x"))).isFalse();
    }
}
