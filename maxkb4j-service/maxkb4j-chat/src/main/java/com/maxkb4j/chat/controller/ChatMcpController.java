package com.maxkb4j.chat.controller;

import com.maxkb4j.chat.service.ChatMcpService;
import com.maxkb4j.chat.service.KnowledgeMcpService;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.system.service.IPortalApi;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatMcpController {

    private final ChatMcpService chatMcpService;
    private final KnowledgeMcpService knowledgeMcpService;
    private final IPortalApi portalApi;

    /**
     * 应用作用域 MCP 端点（对应 Python 的 application/&lt;application_id&gt;/mcp）。
     */
    @Hidden
    @PostMapping("/application/{applicationId}/mcp")
    public Object applicationMcp(@PathVariable String applicationId, HttpServletRequest request) {
        if (!portalApi.isEnableAgentMcpService()) {
            return rpcError("service_disabled", "Agent MCP service is disabled.");
        }
        List<String> allowedOrigins = portalApi.getCorsAllowedOrigins();
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (!isOriginAllowed(allowedOrigins, origin)) {
            return rpcError("origin_not_allowed", "Origin is not allowed.");
        }
        ChatMcpService.McpResult result = chatMcpService.handle(request, applicationId);
        HttpHeaders headers = result.headers();
        addCorsHeaders(headers, allowedOrigins, origin);
        return ResponseEntity.status(result.status())
                .headers(headers)
                .body(result.emitter() != null ? result.emitter() : result.body());
    }

    @Hidden
    @PostMapping(path = "/knowledge/{knowledgeId}/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> knowledgeMcp(@PathVariable String knowledgeId, HttpServletRequest request) {
        if (!portalApi.isEnableKnowledgeBaseApi()) {
            return rpcError("service_disabled", "Knowledge base API is disabled.");
        }
        List<String> allowedOrigins = portalApi.getCorsAllowedOrigins();
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (!isOriginAllowed(allowedOrigins, origin)) {
            return rpcError("origin_not_allowed", "Origin is not allowed.");
        }
        KnowledgeMcpService.McpResult result = knowledgeMcpService.handle(request, knowledgeId);
        HttpHeaders headers = result.headers();
        addCorsHeaders(headers, allowedOrigins, origin);
        return ResponseEntity.status(result.status())
                .headers(headers)
                .body(result.body());
    }

    /**
     * 门户开启跨域后按白名单校验 Origin；未开启或请求未携带 Origin（非浏览器跨域调用）时放行。
     */
    private boolean isOriginAllowed(List<String> allowedOrigins, String origin) {
        if (allowedOrigins == null || !StringUtils.hasText(origin)) {
            return true;
        }
        return allowedOrigins.contains(origin);
    }

    private void addCorsHeaders(HttpHeaders headers, List<String> allowedOrigins, String origin) {
        if (allowedOrigins != null && StringUtils.hasText(origin) && allowedOrigins.contains(origin)) {
            // ACAO 只能回显单个 Origin；多值逗号拼接会被浏览器直接判定跨域失败
            headers.set(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
            headers.set(HttpHeaders.VARY, "Origin");
        }
    }

    private ResponseEntity<Object> rpcError(String code, String message) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("error", Map.of("code", code, "message", message)));
    }

}
