package com.maxkb4j.system.constant;

import java.util.List;

public interface UserLanguage {
    String ZH_CN = "zh-CN";

    String EN_US = "en-US";

    /**
     * 系统支持的语言列表，与 i18n 消息文件保持一致
     */
    List<String> SUPPORTED = List.of(ZH_CN, EN_US);
}
