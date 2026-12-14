package com.maxkb4j.start;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.thymeleaf.ThymeleafAutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;


@EnableScheduling
@EnableCaching
@SpringBootApplication(scanBasePackages = {"com.maxkb4j"}, exclude = ThymeleafAutoConfiguration.class)
public class MaxKb4jApplication {

    private static final String HTTP_CLIENT_BUILDER_FACTORY_PROPERTY = "langchain4j.http.clientBuilderFactory";
    private static final String DEFAULT_HTTP_CLIENT_BUILDER_FACTORY =
            "dev.langchain4j.http.client.spring.restclient.SpringRestClientBuilderFactory";

    public static void main(String[] args) {
        // 类路径上同时存在 spring-restclient 与 jdk 两个 HTTP 客户端时，未显式指定 builder 的组件
        // （工具脚本中的搜索引擎、MCP 等）会在 ServiceLoader 回退时抛出冲突异常，这里统一默认实现
        if (System.getProperty(HTTP_CLIENT_BUILDER_FACTORY_PROPERTY) == null) {
            System.setProperty(HTTP_CLIENT_BUILDER_FACTORY_PROPERTY, DEFAULT_HTTP_CLIENT_BUILDER_FACTORY);
        }
        // 检查是否设置了 active profile，未设置则默认使用 dev
        if (System.getProperty("spring.profiles.active") == null && System.getenv("SPRING_PROFILES_ACTIVE") == null) {
            System.setProperty("spring.profiles.active", "dev");
        }
        SpringApplication.run(MaxKb4jApplication.class, args);
    }

}
