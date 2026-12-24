package com.maxkb4j.start.config;

import com.maxkb4j.common.interceptor.SystemAuthInterceptor;
import com.maxkb4j.chat.interceptor.ChatAuthInterceptor;
import com.maxkb4j.system.interceptor.LocaleInterceptor;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.web.servlet.config.annotation.*;

import java.util.List;


@RequiredArgsConstructor
@Configuration
@EnableConfigurationProperties(WebConfig.CorsProperties.class)
public class WebConfig implements WebMvcConfigurer {

    private final ChatAuthInterceptor chatAuthInterceptor;
    private final LocaleInterceptor localeInterceptor;
    private final SystemAuthInterceptor systemAuthInterceptor;
    private final CorsProperties corsProperties;

    @Override
    public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("async-");
        executor.setVirtualThreads(true);
        configurer.setTaskExecutor(executor);
    }


    /**
     * 注册 sa-token 的拦截器
     */
    @Override
    public void addInterceptors(@NotNull InterceptorRegistry registry) {
        // 国际化语言解析（最高优先级，覆盖所有请求）
        registry.addInterceptor(localeInterceptor)
                .addPathPatterns("/**")
                .order(Integer.MIN_VALUE);
        // 拦截聊天所有请求（默认全部要求携带合法的聊天令牌/应用API Key），
        // 仅放行真正的公开入口，防止会话改删、记录查询、投票、语音等接口被匿名访问
        registry.addInterceptor(chatAuthInterceptor)
                .addPathPatterns("/chat/api/**")
                .excludePathPatterns(
                        // 门户公开查询（业务层按对话用户身份过滤可见应用），无需登录鉴权：
                        // portalApplicationCategory / portalApplication / portalHistoricalConversation / portalConversationQuery
                        "/chat/api/v3/portal/application/category",
                        "/chat/api/v3/portal/application/*/*",
                        "/chat/api/v3/portal/chat/*/*",
                        "/chat/api/v3/portal/chat/*/*/*",
                        "/chat/api/profile",
                        // 应用访问令牌认证信息查询，内部自行校验 accessToken
                        "/chat/api/v3/profile",
                        "/chat/api/v3/chat_user/profile",
                        // 匿名令牌换取入口，内部自行校验 accessToken
                        "/chat/api/v3/auth/anonymous",
                        // 对话用户本地登录与验证码，内部自行校验口令/验证码与 accessToken
                        "/chat/api/v3/auth/login",
                        "/chat/api/v3/captcha",
                        // 门户认证信息，登录页前置调用，仅暴露门户名称、Logo、登录方式与 RSA 公钥
                        "/chat/api/v3/portal/profile",
                        // 公开的第三方嵌入脚本
                        "/chat/api/embed",
                        // 应用 MCP 协议端点，控制器校验门户开关与跨域白名单，服务内部校验 API Key 与 JSON-RPC 参数
                        "/chat/api/v3/mcp",
                        "/chat/api/v3/application/*/mcp",
                        // 知识库 MCP 端点，控制器校验门户开关与跨域白名单，服务内部校验 API Key 与 JSON-RPC 参数
                        "/chat/api/v3/knowledge/*/mcp",
                        // 知识库对外检索端点，服务内部自行校验 API Key、Origin 与请求参数
                        "/chat/api/v3/knowledge/*/retrieve",
                        // 公开分享链接查看（仅返回用户明确分享的记录）
                        "/chat/api/share/{id}");
        // 用户身份解析（填充 UserContext，供业务层获取当前用户；order=1 保证晚于 authInterceptor 解析 USER 会话）
        registry.addInterceptor(systemAuthInterceptor)
                .addPathPatterns("/admin/api/**")
                .excludePathPatterns("/admin/api/profile",
                        "/admin/api/user/login",
                        "/admin/api/user/captcha",
                        "/admin/api/user/send_email",
                        "/admin/api/user/check_code")
                .order(1);
    }



    @Override
    public void addResourceHandlers(@NotNull ResourceHandlerRegistry registry) {
/*        // 映射 doc.html
        registry.addResourceHandler("/doc.html")
                .addResourceLocations("classpath:/META-INF/resources/");
        // 映射 webjars 静态资源
        registry.addResourceHandler("/webjars/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/");*/
    }

    /**
     * 注意：前端路由转发由 SpaForwardFilter 处理，不使用 ViewControllerRegistry
     * 因为 ViewControllerRegistry 的优先级高于@RestController，会导致 API 请求被错误转发
     */

    @Override
    public void addCorsMappings(@NotNull CorsRegistry registry) {
        List<String> allowedOrigins = corsProperties.allowedOrigins() == null
                ? List.of()
                : corsProperties.allowedOrigins().stream()
                        .filter(origin -> origin != null && !origin.isBlank())
                        .map(String::trim)
                        .toList();
        // 未配置白名单时不启用跨域，避免凭据 + 通配源回显任意 Origin
        if (allowedOrigins.isEmpty()) {
            return;
        }

        CorsRegistration registration = registry.addMapping("/**")
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("Content-Disposition")
                .maxAge(300);

        // 通配符仅用于开发调试：此时不允许携带凭据；生产应配置精确来源列表
        boolean wildcard = allowedOrigins.contains("*");
        registration.allowedOriginPatterns(allowedOrigins.toArray(String[]::new))
                .allowCredentials(!wildcard);
    }

    @ConfigurationProperties(prefix = "maxkb4j.cors")
    public record CorsProperties(List<String> allowedOrigins) {
    }
}