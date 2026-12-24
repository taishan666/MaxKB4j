package com.maxkb4j.system.security;

import com.maxkb4j.common.exception.ApiException;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 口令复杂度规则。
 *
 * @author tarzan
 */
@Component
public class PasswordPolicy {

    /**
     * 口令允许的特殊字符，与 MaxKB 的 PASSWORD_REGEX 保持一致
     */
    private static final String PASSWORD_SPECIAL_CHARS = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";

    /**
     * 校验新口令：非空、复杂度与两次输入一致。
     */
    public void validate(String password, String rePassword) {
        if (StringUtils.isBlank(password) || StringUtils.isBlank(rePassword)) {
            throw new ApiException("user.password.empty");
        }
        if (!isValid(password) || !isValid(rePassword)) {
            throw new ApiException("user.password.invalid");
        }
        if (!Objects.equals(password, rePassword)) {
            throw new ApiException("user.password.not.match");
        }
    }

    /**
     * 口令复杂度校验：6-20 位，且同时包含小写字母、大写字母、数字与特殊字符。
     */
    private boolean isValid(String password) {
        if (password.length() < 6 || password.length() > 20) {
            return false;
        }
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean special = false;
        for (char c : password.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else if (PASSWORD_SPECIAL_CHARS.indexOf(c) >= 0) {
                special = true;
            } else {
                // 出现允许字符集之外的字符
                return false;
            }
        }
        return lower && upper && digit && special;
    }
}
