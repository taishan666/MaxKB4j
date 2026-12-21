package com.maxkb4j.start.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证语言文件可被项目使用的 YAML 解析器正确加载，
 * 防止代码引用 i18n 键但语言文件缺失导致原始键直接返回客户端。
 */
class I18nConfigTest {

    @Test
    void modelAuthFailed_hasTranslationsInBothLocales() {
        assertThat(load("i18n/messages_zh_CN.yml").getProperty("model.auth.failed"))
                .isEqualTo("模型鉴权失败");
        assertThat(load("i18n/messages_en_US.yml").getProperty("model.auth.failed"))
                .isEqualTo("Model authentication failed");
    }

    @Test
    void resourceNotFound_hasTranslationsInBothLocales() {
        assertThat(load("i18n/messages_zh_CN.yml").getProperty("resource.not.found"))
                .isEqualTo("资源不存在");
        assertThat(load("i18n/messages_en_US.yml").getProperty("resource.not.found"))
                .isEqualTo("Resource not found");
    }

    @Test
    void apiNotFound_hasTranslationsInBothLocales() {
        assertThat(load("i18n/messages_zh_CN.yml").getProperty("api.not.found"))
                .isEqualTo("接口不存在");
        assertThat(load("i18n/messages_en_US.yml").getProperty("api.not.found"))
                .isEqualTo("API not found");
    }

    private Properties load(String location) {
        YamlPropertiesFactoryBean factory = new YamlPropertiesFactoryBean();
        factory.setResources(new ClassPathResource(location));
        Properties properties = factory.getObject();
        return properties == null ? new Properties() : properties;
    }
}
