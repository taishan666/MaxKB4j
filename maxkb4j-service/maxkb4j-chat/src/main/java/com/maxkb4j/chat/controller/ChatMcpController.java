package com.maxkb4j.chat.controller;

import com.maxkb4j.chat.service.ChatMcpService;
import com.maxkb4j.chat.service.KnowledgeMcpService;
import com.maxkb4j.common.constant.AppConst;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "MaxKB4J开放接口")
@RestController
@RequestMapping(AppConst.CHAT_API_V3)
@RequiredArgsConstructor
public class ChatMcpController {

    private final ChatMcpService chatMcpService;
    private final KnowledgeMcpService knowledgeMcpService;

    /**
     * 应用作用域 MCP 端点（对应 Python 的 application/&lt;application_id&gt;/mcp）。
     */
    @Hidden
    @PostMapping("/application/{applicationId}/mcp")
    public Object applicationMcp(@PathVariable String applicationId, HttpServletRequest request) {
        return toResponse(chatMcpService.handle(request, applicationId));
    }

    @Hidden
    @PostMapping(path = "/knowledge/{knowledgeId}/mcp", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> knowledgeMcp(@PathVariable String knowledgeId, HttpServletRequest request) {
        KnowledgeMcpService.McpResult result = knowledgeMcpService.handle(request, knowledgeId);
        return ResponseEntity.status(result.status())
                .headers(result.headers())
                .body(result.body());
    }

    private Object toResponse(ChatMcpService.McpResult result) {
        if (result.emitter() != null) {
            return ResponseEntity.status(result.status())
                    .headers(result.headers())
                    .body(result.emitter());
        }
        return ResponseEntity.status(result.status())
                .headers(result.headers())
                .body(result.body());
    }

}
