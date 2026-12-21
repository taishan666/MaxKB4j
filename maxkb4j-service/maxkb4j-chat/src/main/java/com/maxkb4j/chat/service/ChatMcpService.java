package com.maxkb4j.chat.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ApplicationApiKeyDTO;
import com.maxkb4j.application.dto.ApplicationSimple;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationApi;
import com.maxkb4j.application.service.IApplicationApiKeyApi;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.common.constant.ContentType;
import com.maxkb4j.common.constant.MessageType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 应用 MCP（streamable HTTP）协议处理，对应 Python 的 chat.views.v3.mcp.mcp_view。
 *
 * <p>与 Python 端保持一致的行为：</p>
 * <ul>
 *   <li>JSON-RPC 2.0：initialize / ping / tools/list / tools/call</li>
 *   <li>通知（无 id）返回 202，不产生响应体</li>
 *   <li>tools/call 在 Accept 含 text/event-stream 时以 SSE 流式返回，期间发送心跳或进度通知</li>
 *   <li>标准 JSON-RPC 错误码：-32600 / -32601 / -32602 / -32603 / -32700 / -32001</li>
 *   <li>认证失败返回 401 并带 WWW-Authenticate: Bearer</li>
 * </ul>
 *
 * <p>Java 端沿用应用 API Key（{@code Authorization: Bearer maxKb4j-xxx}）认证，
 * 等价于 Python v2 的 MCPToolHandler：Key 绑定单一应用，工具为 {@code agent_<appId>}。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMcpService {

    private static final int MAX_BODY_SIZE = 65536;
    private static final Set<String> PROTOCOL_VERSIONS = Set.of("2025-03-26", "2025-06-18", "2025-11-25");
    private static final String DEFAULT_PROTOCOL_VERSION = "2025-06-18";
    private static final String SERVER_NAME = "maxkb-mcp";
    private static final long SSE_HEARTBEAT_SECONDS = 15;
    private static final String AGENT_TOOL_PREFIX = "agent_";

    private static final ScheduledExecutorService HEARTBEAT_EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "mcp-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    private final IApplicationApiKeyApi applicationApiKeyApi;
    private final IApplicationApi applicationApi;
    private final IApplicationChatApi applicationChatApi;

    public record McpResult(int status, HttpHeaders headers, Object body, ResponseBodyEmitter emitter) {
    }

    /**
     * 处理 MCP 请求。
     *
     * @param request       HTTP 请求
     * @param applicationId 应用作用域 id（可选，对应 Python 的 application/&lt;id&gt;/mcp）
     */
    public McpResult handle(HttpServletRequest request, String applicationId) {
        Object requestId = null;
        try {
            ApplicationApiKeyDTO apiKey = authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
            if (StringUtils.hasText(applicationId) && !applicationId.equals(apiKey.getApplicationId())) {
                return rpcError(null, -32601, "Application not accessible.", 403, null);
            }

            JSONObject data = readJson(request);
            if (data == null || !(data.get("method") instanceof String method)) {
                return rpcError(null, -32600, "Invalid Request", 200, null);
            }
            requestId = data.get("id");
            // Python 以 id is None 判定通知：无 id 或显式 null 均不返回响应体
            if (requestId == null) {
                return new McpResult(202, headers(202), null, null);
            }

            Object paramsObj = data.get("params");
            if (paramsObj != null && !(paramsObj instanceof JSONObject)) {
                return rpcError(requestId, -32602, "Invalid params.", 200, null);
            }
            JSONObject params = paramsObj == null ? new JSONObject() : (JSONObject) paramsObj;

            String accept = request.getHeader(HttpHeaders.ACCEPT);
            switch (method) {
                case "initialize" -> {
                    return rpcResult(requestId, initialize(params));
                }
                case "ping" -> {
                    return rpcResult(requestId, Map.of());
                }
                case "tools/list" -> {
                    return rpcResult(requestId, listTools(apiKey));
                }
                case "tools/call" -> {
                    if (accept != null && accept.contains(MediaType.TEXT_EVENT_STREAM_VALUE)) {
                        return streamToolCall(apiKey, params, requestId);
                    }
                    return rpcResult(requestId, callTool(apiKey, params));
                }
                default -> {
                    return rpcError(requestId, -32601, "Method not found: " + method, 200, null);
                }
            }
        } catch (AuthenticationException e) {
            return rpcError(requestId, -32001, e.getMessage(), 401, null);
        } catch (JSONException e) {
            return rpcError(null, -32700, "Parse error", 400, null);
        } catch (IllegalArgumentException e) {
            return rpcError(requestId, -32602, e.getMessage(), 200, null);
        } catch (Exception e) {
            log.error("MCP request failed: {}", e.getMessage(), e);
            return rpcError(requestId, -32603, "Internal error: " + safeMessage(e), 200, null);
        }
    }

    private ApplicationApiKeyDTO authenticate(String authorization) {
        if (!StringUtils.hasText(authorization)) {
            throw new AuthenticationException("Chat user API key is required");
        }
        String[] parts = authorization.trim().split("\\s+");
        if (parts.length != 2 || !"bearer".equalsIgnoreCase(parts[0])
                || parts[1].length() < 8 || parts[1].length() > 1024) {
            throw new AuthenticationException("Invalid API key");
        }
        ApplicationApiKeyDTO apiKey = applicationApiKeyApi.getBySecretKey(parts[1]);
        if (apiKey == null || !Boolean.TRUE.equals(apiKey.getIsActive())) {
            throw new AuthenticationException("Invalid API key");
        }
        return apiKey;
    }

    private JSONObject readJson(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith(MediaType.APPLICATION_JSON_VALUE)) {
            throw new IllegalArgumentException("Use application/json.");
        }
        try {
            byte[] body = readLimited(request.getInputStream(), MAX_BODY_SIZE);
            return JSON.parseObject(new String(body, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalArgumentException("Request body is too large.", e);
        }
    }

    private byte[] readLimited(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            total += n;
            if (total > limit) {
                throw new IOException("Request body is too large.");
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private Map<String, Object> initialize(JSONObject params) {
        String requestedVersion = params.getString("protocolVersion");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", PROTOCOL_VERSIONS.contains(requestedVersion) ? requestedVersion : DEFAULT_PROTOCOL_VERSION);
        result.put("serverInfo", Map.of("name", SERVER_NAME, "version", "1.0.0"));
        result.put("capabilities", Map.of("tools", Map.of()));
        return result;
    }

    private Map<String, Object> listTools(ApplicationApiKeyDTO apiKey) {
        ApplicationSimple app = applicationApi.getAppSimpleById(apiKey.getApplicationId());
        String name = app == null ? "" : app.getName();
        String desc = app == null ? "" : app.getDesc();
        String description = (name + " " + (desc == null ? "" : desc)).trim();

        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("name", AGENT_TOOL_PREFIX + apiKey.getApplicationId());
        tool.put("description", description);
        tool.put("inputSchema", agentInputSchema(false));
        return Map.of("tools", List.of(tool));
    }

    private Map<String, Object> agentInputSchema(boolean withApplicationId) {
        Map<String, Object> properties = new LinkedHashMap<>();
        if (withApplicationId) {
            properties.put("application_id", Map.of(
                    "type", "string",
                    "description", "Id of the agent to call."));
        }
        properties.put("message", Map.of("type", "string", "description", "The message to send to the AI."));
        properties.put("chat_id", Map.of(
                "type", "string",
                "description", "Conversation id returned by a previous call. Pass it to continue the same conversation."));
        properties.put("form_data", Map.of("type", "object", "description", "Values for the application's input parameters."));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        List<String> required = new ArrayList<>();
        if (withApplicationId) {
            required.add("application_id");
        }
        required.add("message");
        schema.put("required", required);
        return schema;
    }

    private Object callTool(ApplicationApiKeyDTO apiKey, JSONObject params) {
        String name = params.getString("name");
        String expected = AGENT_TOOL_PREFIX + apiKey.getApplicationId();
        if (!expected.equals(name)) {
            throw new IllegalArgumentException("Unknown tool: " + name);
        }
        JSONObject args = params.getJSONObject("arguments");
        return callAgent(apiKey, args == null ? new JSONObject() : args);
    }

    private Map<String, Object> callAgent(ApplicationApiKeyDTO apiKey, JSONObject args) {
        String message = args.getString("message");
        if (!StringUtils.hasText(message)) {
            throw new IllegalArgumentException("Invalid params: 'arguments.message' is required");
        }

        Map<String, Object> formData = parseFormData(args.get("form_data"));
        String chatId = args.getString("chat_id");
        if (!StringUtils.hasText(chatId)) {
            chatId = applicationChatApi.chatOpen(apiKey.getApplicationId(), false, apiKey.getId());
        }

        ChatParams chatParams = ChatParams.builder()
                .message(InputMessage.builder().type(MessageType.QUESTION).content(message).build())
                .formData(formData)
                .reChat(false)
                .stream(false)
                .chatId(chatId)
                .build();
        ChatState chatState = ChatState.builder()
                .appId(apiKey.getApplicationId())
                // 以 API Key 实体 id 作为稳定 chatUserId：同一 Key 的调用共享同一统计行，
                // accessNum 每日上限对 MCP 调用生效，也不会每次调用都新增统计行（客户数趋势虚高）
                .chatUserId(apiKey.getId())
                .chatUserType(ChatUserType.APPLICATION_API_KEY)
                .source(ChatSource.API_CALL)
                .build();
        ChatResponse chatResponse = applicationChatApi.chatMessage(chatParams, chatState, null);
        String answer = extractAnswer(chatResponse);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", List.of(Map.of("type", "text", "text", answer)));
        result.put("structuredContent", Map.of("answer", answer, "chat_id", chatId));
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseFormData(Object value) {
        if (value instanceof JSONObject jsonObject) {
            return new LinkedHashMap<>(jsonObject);
        }
        if (value instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, Object>) map);
        }
        return Map.of();
    }

    private String extractAnswer(ChatResponse response) {
        if (response == null || response.getMessages() == null) {
            return "";
        }
        StringBuilder answer = new StringBuilder();
        // ChatResponse.messages 是 MessageContent 块数组（见 KernelOutputManager.messages），
        // 每块自带 type / content 字段，取 TEXT 块拼接为最终回答
        for (Object item : response.getMessages()) {
            if (!(item instanceof JSONObject content)) {
                continue;
            }
            String type = content.getString("type");
            if (ContentType.TEXT.equals(type)) {
                String text = content.getString("content");
                if (StringUtils.hasText(text)) {
                    answer.append(text);
                }
            }
        }
        return answer.toString().replaceAll("<tool_calls_render>.*?</tool_calls_render>", "");
    }

    private McpResult streamToolCall(ApplicationApiKeyDTO apiKey, JSONObject params, Object requestId) {
        ResponseBodyEmitter emitter = new ResponseBodyEmitter();
        JSONObject meta = params.getJSONObject("_meta");
        Object progressToken = meta == null ? null : meta.get("progressToken");
        AtomicInteger progress = new AtomicInteger();

        // 后台线程执行智能体调用，避免阻塞请求线程
        CompletableFuture<Map.Entry<String, Object>> future = CompletableFuture.supplyAsync(() -> {
            try {
                return Map.<String, Object>entry("result", callTool(apiKey, params));
            } catch (Exception e) {
                return Map.<String, Object>entry("error", rpcErrorBody(requestId, errorCode(e), errorText(e)));
            }
        });

        java.util.concurrent.ScheduledFuture<?> heartbeat = HEARTBEAT_EXECUTOR.scheduleAtFixedRate(() -> {
            int tick = progress.incrementAndGet();
            try {
                if (progressToken == null) {
                    emitter.send(": ping\n\n");
                } else {
                    Map<String, Object> notification = new LinkedHashMap<>();
                    notification.put("jsonrpc", "2.0");
                    notification.put("method", "notifications/progress");
                    notification.put("params", Map.of(
                            "progressToken", progressToken,
                            "progress", tick,
                            "message", "Agent is working"));
                    emitter.send(sseEvent(notification));
                }
            } catch (Exception e) {
                // 客户端已断开，取消任务，避免后台继续跑完
                future.cancel(true);
            }
        }, SSE_HEARTBEAT_SECONDS, SSE_HEARTBEAT_SECONDS, TimeUnit.SECONDS);

        future.whenComplete((entry, throwable) -> {
            heartbeat.cancel(false);
            try {
                if (throwable != null) {
                    emitter.send(sseEvent(rpcErrorBody(requestId, -32603, "Internal error: " + safeMessage(throwable))));
                } else if ("result".equals(entry.getKey())) {
                    emitter.send(sseEvent(rpcResultBody(requestId, entry.getValue())));
                } else {
                    emitter.send(sseEvent(entry.getValue()));
                }
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
        });

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/event-stream;charset=UTF-8"));
        headers.setCacheControl("no-cache");
        headers.set("X-Accel-Buffering", "no");
        return new McpResult(200, headers, null, emitter);
    }

    private String sseEvent(Object data) {
        return "event: message\ndata: " + JSON.toJSONString(data) + "\n\n";
    }

    private int errorCode(Exception e) {
        if (e instanceof IllegalArgumentException) {
            return -32602;
        }
        return -32603;
    }

    private String errorText(Exception e) {
        if (e instanceof IllegalArgumentException) {
            return safeMessage(e);
        }
        return "Internal error: " + safeMessage(e);
    }

    private String safeMessage(Throwable e) {
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }

    private McpResult rpcResult(Object id, Object result) {
        HttpHeaders headers = headers(200);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new McpResult(200, headers, rpcResultBody(id, result), null);
    }

    private Map<String, Object> rpcResultBody(Object id, Object result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("result", result);
        return body;
    }

    private McpResult rpcError(Object id, int code, String message, int status, ResponseBodyEmitter emitter) {
        return new McpResult(status, headers(status), rpcErrorBody(id, code, message), emitter);
    }

    private Map<String, Object> rpcErrorBody(Object id, int code, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("error", Map.of("code", code, "message", message));
        return body;
    }

    private HttpHeaders headers(int status) {
        HttpHeaders headers = new HttpHeaders();
        headers.setCacheControl("no-store");
        headers.set("X-Content-Type-Options", "nosniff");
        if (status == 401) {
            headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return headers;
    }

    private static class AuthenticationException extends RuntimeException {
        AuthenticationException(String message) {
            super(message);
        }
    }
}
