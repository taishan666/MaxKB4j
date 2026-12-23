package com.maxkb4j.common.exception;

import com.maxkb4j.common.util.I18nUtil;

/**
 * 导出 Skills 时 MaxKB 访问地址无效，触发时返回 HTTP 400
 */
public class InvalidSkillBaseUrlException extends RuntimeException {

    public InvalidSkillBaseUrlException() {
        super(I18nUtil.get("application.export.invalid_base_url"));
    }
}
