package com.maxkb4j.common.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.jwt.error.SaJwtErrorCode;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.exception.*;
import com.maxkb4j.common.util.I18nUtil;
import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.ModelNotFoundException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.model.ModelDisabledException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import javax.crypto.BadPaddingException;
import java.io.IOException;
import java.util.stream.Collectors;


/**
 * 异常统一处理
 *
 * @author tarzan liu
 * @date 2025年3月11日
 * @since JDK17
 */
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 后端接口统一前缀（见 AppConst：ADMIN_API / CHAT_API），
     * 接口请求未命中控制器时属于“接口不存在”，不应按静态资源处理
     */
    private static final String[] API_PREFIXES = {"/admin/api", "/chat/api"};

    /**
     * 处理 @RequestParam/@PathVariable 约束违反异常（@Validated 触发）
     */
    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseBody
    public R<String> handleConstraintViolationException(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        log.warn("约束违反异常: {}", message);
        return R.fail(400, message);
    }

    // 捕获未登录异常
    @ExceptionHandler(NotLoginException.class)
    @ResponseBody
    public R<String> handleNotLogin(NotLoginException e, HttpServletResponse response) {
        log.error("未登录异常: {}", e.getMessage());
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 设置HTTP状态码为401
        String message = switch (e.getType()) {
            case NotLoginException.TOKEN_TIMEOUT -> "auth.token.expired";
            case NotLoginException.INVALID_TOKEN, NotLoginException.NO_PREFIX,
                 NotLoginException.TOKEN_FREEZE -> "auth.token.invalid";
            default -> "login.not.login";
        };
        return R.fail(401, message);
    }

    @ExceptionHandler(SaJwtException.class)
    @ResponseBody
    public R<String> handleSaJwtException(SaJwtException e, HttpServletResponse response) {
        log.error("SaJwt 异常: {}", e.getMessage());
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); // 设置HTTP状态码为401
        String message = e.getCode() == SaJwtErrorCode.CODE_30204
                ? "auth.token.expired" : "auth.token.invalid";
        return R.fail(401, message);
    }


    @ExceptionHandler(NotPermissionException.class)
    @ResponseBody
    public R<String> handleException(NotPermissionException e, HttpServletResponse response) {
        log.error("无此权限异常: {}", e.getMessage(), e);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN); // 设置HTTP状态码为403
        return R.fail(403, "auth.permission.denied");
    }


    @ExceptionHandler(NotRoleException.class)
    @ResponseBody
    public R<String> handleException(NotRoleException e, HttpServletResponse response) {
        log.error("角色权限异常: {}", e.getMessage(), e);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN); // 设置HTTP状态码为403
        return R.fail(403, "auth.permission.denied");
    }


    /**
     * 处理资源不存在异常（NoResourceFoundException）
     * <p>浏览器请求了不存在的静态资源（前端版本更新后的旧哈希资源、扫描器探测等），
     * 属于正常 404，仅记录 warn 日志并返回 404，不应按未知异常打印堆栈、返回 500。</p>
     * <p>后端接口（{@code /admin/api/**}、{@code /chat/api/**}）未命中控制器时同样会抛出该异常，
     * 此时属于“接口不存在”，与静态资源区分处理。</p>
     */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseBody
    public R<String> handleNoResourceFoundException(NoResourceFoundException e,
                                                    HttpServletRequest request,
                                                    HttpServletResponse response) {
        if (isApiRequest(request)) {
            log.warn("接口不存在: {} {}", request.getMethod(), request.getRequestURI());
            return R.fail(HttpServletResponse.SC_NOT_FOUND, "api.not.found");
        }
        log.warn("静态资源不存在: {}", e.getResourcePath());
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);// 设置HTTP状态码为404
        return R.fail(HttpServletResponse.SC_NOT_FOUND, "resource.not.found");
    }

    /**
     * 判断当前请求是否为后端接口请求（/admin/api/**、/chat/api/**），已剥离 context-path
     */
    private boolean isApiRequest(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String uri = request.getRequestURI();
        if (uri == null) {
            return false;
        }
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        for (String prefix : API_PREFIXES) {
            if (uri.equals(prefix) || uri.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    @ExceptionHandler(UserIdentityException.class)
    @ResponseBody
    public R<String> handleException(UserIdentityException e, HttpServletResponse response) {
        response.setStatus(460); // 设置HTTP状态码为401
        log.error("用户身份鉴定异常: {}", e.getMessage(), e);
        return R.fail(460, "auth.identity.failed");
    }

    @ExceptionHandler(AccessNumLimitException.class)
    @ResponseBody
    public R<String> handleException(AccessNumLimitException e, HttpServletResponse response) {
        response.setStatus(461); // 设置HTTP状态码为461
        log.error("用户对话次数超过限制异常: {}", e.getMessage(), e);
        return R.fail(461, "chat.access.limit.exceeded");
    }


    @ExceptionHandler(BadPaddingException.class)
    @ResponseBody
    public R<String> handleException(BadPaddingException e) {
        log.error("RSA解密异常: {}", e.getMessage(), e);
        return R.fail(400, "auth.decrypt.failed");
    }

    @ExceptionHandler(NullPointerException.class)
    @ResponseBody
    public R<String> handleException(NullPointerException e) {
        log.error("空指针异常", e);
        // 不泄露异常详情给客户端
        return R.fail(500, "common.system.error");
    }

    /**
     * 处理异步请求不可用异常（客户端断开连接）
     * SSE 流式响应时客户端关闭连接会触发此异常，属于正常情况，静默处理
     */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleAsyncRequestNotUsable(AsyncRequestNotUsableException e) {
        // 仅记录 debug 级别日志，不抛出异常，避免干扰正常业务流程
        log.debug("Client disconnected during async request: {}", e.getMessage());
    }

    /**
     * 处理客户端断开连接导致的 IOException
     * 浏览器快速刷新/取消请求时，服务端仍在向 socket 写响应，会抛出：
     * - "你的主机中的软件中止了一个已建立的连接" (Windows)
     * - "Connection reset by peer" / "Broken pipe" (Linux)
     * 这些是正常的客户端行为，不应作为 ERROR 打印完整堆栈。
     */
    @ExceptionHandler(IOException.class)
    public void handleClientAbort(IOException e, HttpServletResponse response) {
        if (isClientAbortException(e)) {
            log.debug("Client aborted connection: {}", e.getMessage());
            return;
        }
        // 非客户端断开的 IO 异常，仍按未知异常处理
        log.error("IO 异常", e);
        if (!response.isCommitted()) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private boolean isClientAbortException(IOException e) {
        String msg = e.getMessage();
        if (msg == null) {
            return false;
        }
        String lower = msg.toLowerCase();
        return lower.contains("broken pipe")
                || lower.contains("connection reset")
                || lower.contains("connection was aborted")
                || lower.contains("an established connection was aborted")
                || msg.contains("你的主机中的软件中止了一个已建立的连接")
                || msg.contains("远程主机强迫关闭了一个现有的连接");
    }


    /**
     * 处理 @RequestBody 参数校验失败异常（@Valid 触发）
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseBody
    public R<String> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("参数校验失败: {}", message);
        return R.fail(400, message);
    }

    @ExceptionHandler(ModelDisabledException.class)
    @ResponseBody
    public R<String> handleException(ModelDisabledException e) {
        log.warn("模型禁用异常: {}", e.getMessage());
        return R.fail(503, "model.disabled");
    }


    @ExceptionHandler(ApiException.class)
    @ResponseBody
    public R<String> handleException(ApiException e) {
        log.error("Api异常: {}", e.getMessage());
        // ApiException 通常携带用户友好的错误码，直接返回
        return R.fail(400, e.getMessage());
    }

    @ExceptionHandler(InvalidSkillBaseUrlException.class)
    @ResponseBody
    public R<String> handleInvalidSkillBaseUrl(InvalidSkillBaseUrlException e, HttpServletResponse response) {
        log.warn("导出Skills访问地址无效: {}", e.getMessage());
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return R.fail(400, e.getMessage());
    }

    @ExceptionHandler(RateLimitException.class)
    @ResponseBody
    public R<String> handleException(RateLimitException e) {
        log.error("RateLimitException: {}", e.getMessage());
        // 不向客户端透传模型服务商的原始错误信息，统一走 i18n 键
        return R.fail(429, I18nUtil.get("rate.limit.exceeded"));
    }

    @ExceptionHandler(LoginException.class)
    @ResponseBody
    public R<String> handleException(LoginException e) {
        log.error("登录异常: {}", e.getMessage());
        // 返回通用错误码，避免泄露具体原因
        return R.fail(401, e.getMessage());
    }

    @ExceptionHandler(AccessException.class)
    @ResponseBody
    public R<String> handleException(AccessException e) {
        log.error("禁止访问异常: {}", e.getMessage(), e);
        return R.fail(403, "access.denied");
    }


    /**
     * 接口限流超出，返回 HTTP 429 Too Many Requests
     */
    @ExceptionHandler(RateLimitExceededException.class)
    @ResponseBody
    public R<String> handleRateLimitExceeded(RateLimitExceededException e, HttpServletResponse response) {
        response.setStatus(429);
        return R.fail(429, "rate.limit.exceeded");
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseBody
    public R<String> handleException(AuthenticationException e) {
        log.error("模型接口token鉴权失败: {}", e.getMessage(), e);
        return R.fail(401, "model.auth.failed");
    }

    @ExceptionHandler(InvalidRequestException.class)
    @ResponseBody
    public R<String> handleException(InvalidRequestException e) {
        log.error("模型接口请求失败: {}", e.getMessage(), e);
        return R.fail(400, "model.request.invalid");
    }

    @ExceptionHandler(SecurityException.class)
    @ResponseBody
    public R<String> handleException(SecurityException e) {
        return R.fail(403, "security.violation");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseBody
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public R<String> handleException(IllegalArgumentException e) {
        log.error("非法参数: {}", e.getMessage(), e);
        return R.fail(400, "invalid.argument");
    }

    @ExceptionHandler(FileLimitExceededException.class)
    @ResponseBody
    public R<String> handleException(FileLimitExceededException e) {
        log.error("业务规则校验失败: {}", e.getMessage(), e);
        return R.fail(413, "file.size.exceeded");
    }

    @ExceptionHandler(ModelNotFoundException.class)
    @ResponseBody
    public R<String> handleException(ModelNotFoundException e) {
        log.error("模型不存在异常", e);
        return R.fail(404, "model.name.not.found");
    }


    @ExceptionHandler(RuntimeException.class)
    @ResponseBody
    public R<String> handleException(RuntimeException e) {
        log.error("运行时异常", e);
        return R.fail(500, I18nUtil.get("common.system.error"));
    }

    @ExceptionHandler(Exception.class)
    @ResponseBody
    public R<String> handleException(Exception e) {
        log.error("未知异常", e);
        return R.fail(500, I18nUtil.get("common.system.error"));
    }


}

