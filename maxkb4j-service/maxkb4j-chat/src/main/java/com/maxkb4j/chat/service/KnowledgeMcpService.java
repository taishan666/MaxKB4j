package com.maxkb4j.chat.service;

import cn.hutool.core.collection.CollUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.knowledge.dto.KnowledgeSimple;
import com.maxkb4j.knowledge.dto.ParagraphQuery;
import com.maxkb4j.knowledge.service.IKnowledgeApi;
import com.maxkb4j.knowledge.service.IRetrieveApi;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
import com.maxkb4j.system.dto.ChatUserApiKeyDTO;
import com.maxkb4j.system.service.IChatUserApiKeyApi;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 知识库 MCP（streamable HTTP）协议处理，对应 Python 的 knowledge_mcp_view / mcp_response。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeMcpService {

    private static final int MAX_BODY_SIZE = 65536;
    private static final int MAX_QUERY_TEXT_LENGTH = 8000;
    private static final int MAX_QUERY_IMAGE_COUNT = 10;
    private static final Set<String> PROTOCOL_VERSIONS = Set.of("2025-03-26", "2025-06-18", "2025-11-25");
    private static final String DEFAULT_PROTOCOL_VERSION = "2025-06-18";
    private static final Set<String> SEARCH_MODES = Set.of("embedding", "keywords", "blend");

    private final IChatUserApiKeyApi chatUserApiKeyApi;
    private final IKnowledgeApi knowledgeApi;
    private final IRetrieveApi retrieveApi;

    public record McpResult(int status, HttpHeaders headers, Object body) {
    }

    public McpResult handle(HttpServletRequest request, String knowledgeId) {
        Object requestId = null;
        try {
            checkOrigin(request);
            String userId=authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
            KnowledgeSimple knowledge = authorizeExternal(knowledgeId);
            JSONObject data = readJson(request);

            String accept = request.getHeader(HttpHeaders.ACCEPT);
            if (accept == null || !accept.contains("application/json") || !accept.contains("text/event-stream")) {
                return rpcError(null, -32600, "Accept must include application/json and text/event-stream.", 406);
            }
            String protocolVersion = request.getHeader("MCP-Protocol-Version");
            if (StringUtils.hasText(protocolVersion) && !PROTOCOL_VERSIONS.contains(protocolVersion)) {
                return rpcError(null, -32600, "Unsupported protocol version.", 400);
            }

            if (data == null || !"2.0".equals(data.getString("jsonrpc"))
                    || !(data.get("method") instanceof String method)) {
                return rpcError(null, -32600, "Invalid Request", 200);
            }
            boolean hasId = data.containsKey("id");
            requestId = data.get("id");
            if (hasId && (!(requestId instanceof String || requestId instanceof Number))) {
                return rpcError(null, -32600, "Invalid request ID.", 200);
            }
            Object paramsObj = data.get("params");
            if (paramsObj != null && !(paramsObj instanceof JSONObject)) {
                return hasId
                        ? rpcError(requestId, -32602, "Invalid params.", 200)
                        : new McpResult(400, headers(400), null);
            }
            // 通知（无 id）不返回响应体，与 Python HttpResponse(status=202) 一致
            if (!hasId) {
                return new McpResult(202, headers(202), null);
            }

            JSONObject params = paramsObj == null ? new JSONObject() : (JSONObject) paramsObj;
            Object result;
            switch (method) {
                case "initialize" -> result = initialize(params);
                case "ping" -> result = Map.of();
                case "tools/list" -> result = listTools(knowledge);
                case "tools/call" -> result = callTool(params,userId, knowledge.getId());
                default -> {
                    return rpcError(requestId, -32601, "Method not found.", 200);
                }
            }
            return rpcResult(requestId, result);
        } catch (RetrievalException e) {
            return retrievalError(e);
        } catch (JSONException e) {
            return rpcError(null, -32700, "Parse error.", 400);
        } catch (IllegalArgumentException e) {
            return rpcError(requestId, -32602, "Invalid params.", 200);
        } catch (Exception e) {
            log.error("Knowledge MCP failed: {}", e.getMessage(), e);
            return rpcError(requestId, -32603, "Knowledge retrieval failed.", 503);
        }
    }

    private void checkOrigin(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (!StringUtils.hasText(origin)) {
            return;
        }
        String scheme = request.getScheme();
        int port = request.getServerPort();
        boolean defaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        String expected = scheme + "://" + request.getServerName() + (defaultPort ? "" : ":" + port);
        if (!origin.equals(expected)) {
            throw new RetrievalException("invalid_origin", "Origin is not allowed.", 403);
        }
    }

    private String authenticate(String authorization) {
        if (!StringUtils.hasText(authorization)) {
            throw new RetrievalException("authentication_required", "A chat user API key is required.", 401);
        }
        String[] parts = authorization.trim().split("\\s+");
        if (parts.length != 2 || !"bearer".equalsIgnoreCase(parts[0])
                || parts[1].length() < 16 || parts[1].length() > 1024) {
            throw new RetrievalException("invalid_api_key", "Invalid API key.", 401);
        }
        ChatUserApiKeyDTO apiKey = chatUserApiKeyApi.getBySecretKey(parts[1]);
        if (apiKey == null || !Boolean.TRUE.equals(apiKey.getIsActive())) {
            throw new RetrievalException("invalid_api_key", "Invalid API key.", 401);
        }
        return apiKey.getUserId();
    }

    private KnowledgeSimple authorizeExternal(String knowledgeId) {
        KnowledgeSimple knowledge = knowledgeApi.getSimpleKnowledgeById(knowledgeId);
        if (knowledge == null || knowledgeApi.isExternalServiceEnabled(knowledgeId)) {
            throw new RetrievalException("service_unavailable", "Retrieval service is unavailable.", 404);
        }
        return knowledge;
    }

    private JSONObject readJson(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
            throw new RetrievalException("invalid_content_type", "Use application/json.", 415);
        }
        if (request.getContentLengthLong() > MAX_BODY_SIZE) {
            throw new RetrievalException("request_too_large", "Request body is too large.", 413);
        }
        try {
            byte[] body = readLimited(request.getInputStream(), MAX_BODY_SIZE);
            return JSON.parseObject(new String(body, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RetrievalException("request_too_large", "Request body is too large.", 413);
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
                throw new RetrievalException("request_too_large", "Request body is too large.", 413);
            }
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    private Map<String, Object> initialize(JSONObject params) {
        if (!(params.get("protocolVersion") instanceof String)
                || !(params.get("capabilities") instanceof JSONObject)
                || !(params.get("clientInfo") instanceof JSONObject)) {
            throw new IllegalArgumentException("Invalid initialization parameters.");
        }
        String requestedVersion = params.getString("protocolVersion");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("protocolVersion", PROTOCOL_VERSIONS.contains(requestedVersion) ? requestedVersion : DEFAULT_PROTOCOL_VERSION);
        result.put("serverInfo", Map.of("name", "maxkb-knowledge-mcp", "version", "1.0.0"));
        result.put("capabilities", Map.of("tools", Map.of()));
        return result;
    }

    private Map<String, Object> listTools(KnowledgeSimple knowledge) {
        String toolName = "knowledge_" + knowledge.getId();
        String description = "检索知识库：" + knowledge.getName();
        if (StringUtils.hasText(knowledge.getDesc())) {
            description = description + "\n" + knowledge.getDesc();
        }
        Map<String, Object> tool = new LinkedHashMap<>();
        tool.put("name", toolName);
        tool.put("description", description);
        tool.put("inputSchema", retrievalInputSchema());
        return Map.of("tools", List.of(tool));
    }

    private Map<String, Object> retrievalInputSchema() {
        Map<String, Object> imageItem = new LinkedHashMap<>();
        imageItem.put("type", "object");
        imageItem.put("required", List.of("file_id"));
        imageItem.put("properties", Map.of(
                "file_id", Map.of("type", "string", "format", "uuid"),
                "name", Map.of("type", "string"),
                "url", Map.of("type", "string", "description", "Optional attachment metadata. The file_id selects the image.")));

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("queryText", Map.of("type", "string", "maxLength", MAX_QUERY_TEXT_LENGTH,
                "description", "Search text. Optional when images are supplied."));
        properties.put("imageList", Map.of("type", "array",
                "description", "Images uploaded by the current chat user. Use embedding or blend search.",
                "maxItems", MAX_QUERY_IMAGE_COUNT, "items", imageItem));
        properties.put("topNumber", Map.of("type", "integer", "minimum", 1, "maximum", 50, "default", 5));
        properties.put("similarity", Map.of("type", "number", "minimum", 0, "maximum", 1, "default", 0));
        properties.put("searchMode", Map.of("type", "string", "enum", List.of("embedding", "keywords", "blend"),
                "default", "embedding"));

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("required", List.of());
        schema.put("properties", properties);
        schema.put("anyOf", List.of(
                Map.of("required", List.of("queryText"), "properties", Map.of("queryText", Map.of("pattern", "\\S"))),
                Map.of("required", List.of("imageList"), "properties", Map.of("imageList", Map.of("minItems", 1)))));
        return schema;
    }

    private Object callTool(JSONObject params, String userId,String knowledgeId) {
        String toolName = "knowledge_" + knowledgeId;
        if (!toolName.equals(params.getString("name"))) {
            throw new IllegalArgumentException("Unknown tool.");
        }
        JSONObject arguments;
        try {
            arguments = params.getJSONObject("arguments");
        } catch (JSONException e) {
            return toolError("Invalid arguments.");
        }
        return retrieveResult(knowledgeId,userId, arguments == null ? new JSONObject() : arguments);
    }

    private Object retrieveResult(String knowledgeId, String userId,JSONObject arguments) {
        try {
            String queryText = arguments.getString("queryText");
            if (StringUtils.hasText(queryText) && queryText.length() > MAX_QUERY_TEXT_LENGTH) {
                throw new IllegalArgumentException("queryText is too long.");
            }
            JSONArray jsonArray  = arguments.getJSONArray("imageList");
            List<OssFile> imageList = CollUtil.isEmpty(jsonArray)
                    ? Collections.emptyList()
                    : jsonArray.toJavaList(OssFile.class);
            if (!StringUtils.hasText(queryText)) {
                if (imageList != null && !imageList.isEmpty()) {
                    return toolError("Image-only retrieval is not supported by this implementation.");
                }
                throw new IllegalArgumentException("queryText or imageList is required.");
            }
            if (imageList != null && imageList.size() > MAX_QUERY_IMAGE_COUNT) {
                throw new IllegalArgumentException("imageList is too long.");
            }

            int topNumber = 5;
            Object top = arguments.get("topNumber");
            if (top instanceof Number number) {
                topNumber = number.intValue();
            }
            if (topNumber < 1 || topNumber > 50) {
                throw new IllegalArgumentException("topNumber must be between 1 and 50.");
            }
            float similarity = 0f;
            Object threshold = arguments.get("similarity");
            if (threshold instanceof Number number) {
                similarity = number.floatValue();
            }
            if (similarity < 0 || similarity > 1) {
                throw new IllegalArgumentException("similarity must be between 0 and 1.");
            }
            String searchMode = arguments.getString("searchMode");
            if (!StringUtils.hasText(searchMode)) {
                searchMode = "embedding";
            }
            if (!SEARCH_MODES.contains(searchMode)) {
                throw new IllegalArgumentException("Invalid searchMode.");
            }
            // Python blend 对应 Java 的 hybrid，keywords 在 Java 中同名
            String javaSearchMode = "blend".equals(searchMode) ? "hybrid" : searchMode;
            KnowledgeSetting setting = new KnowledgeSetting();
            setting.setTopN(topNumber);
            setting.setSimilarity(similarity);
            setting.setSearchMode(javaSearchMode);
            List<ParagraphRagVO> paragraphs = retrieveApi.authSearch(ChatUserType.CHAT_USER,userId,List.of(knowledgeId), List.of(), ParagraphQuery.builder()
                    .queryText(queryText)
                    .imageList(List.of())
                    .searchMode("blend".equals(searchMode) ? "hybrid" : searchMode)
                    .similarity(similarity)
                    .topNumber(topNumber)
                    .build());
            List<Map<String, Object>> hits = paragraphs.stream().map(paragraph -> {
                Map<String, Object> hit = new LinkedHashMap<>();
                hit.put("paragraph_id", paragraph.getId());
                hit.put("document_id", paragraph.getDocumentId());
                hit.put("title", paragraph.getTitle());
                hit.put("content", truncate(paragraph.getContent(), MAX_QUERY_TEXT_LENGTH));
                hit.put("similarity", paragraph.getSimilarity() == null ? 0.0 : paragraph.getSimilarity());
                hit.put("knowledge_id", paragraph.getKnowledgeId());
                hit.put("knowledge_name", paragraph.getKnowledgeName());
                hit.put("document_name", paragraph.getDocumentName());
                return hit;
            }).toList();

            Map<String, Object> output = new LinkedHashMap<>();
            output.put("knowledge_id", knowledgeId);
            output.put("hits", hits);
            return jsonResult(output);
        } catch (IllegalArgumentException e) {
            return toolError(e.getMessage());
        } catch (Exception e) {
            log.error("Knowledge MCP retrieve failed: {}", e.getMessage(), e);
            return toolError("Knowledge retrieval failed.");
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private Map<String, Object> jsonResult(Object data) {
        Map<String, Object> text = new LinkedHashMap<>();
        text.put("type", "text");
        text.put("text", JSON.toJSONString(data));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("content", List.of(text));
        result.put("structuredContent", data);
        return result;
    }

    private Map<String, Object> toolError(String text) {
        Map<String, Object> textContent = new LinkedHashMap<>();
        textContent.put("type", "text");
        textContent.put("text", text);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("isError", true);
        result.put("content", List.of(textContent));
        return result;
    }

    private McpResult rpcResult(Object id, Object result) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("result", result);
        return new McpResult(200, headers(200), body);
    }

    private McpResult rpcError(Object id, int code, String message, int status) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jsonrpc", "2.0");
        body.put("id", id);
        body.put("error", Map.of("code", code, "message", message));
        return new McpResult(status, headers(status), body);
    }

    private McpResult retrievalError(RetrievalException e) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", Map.of("code", e.code, "message", e.getMessage()));
        return new McpResult(e.status, headers(e.status), body);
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

    private static class RetrievalException extends RuntimeException {
        private final String code;
        private final int status;

        RetrievalException(String code, String message, int status) {
            super(message);
            this.code = code;
            this.status = status;
        }
    }
}
