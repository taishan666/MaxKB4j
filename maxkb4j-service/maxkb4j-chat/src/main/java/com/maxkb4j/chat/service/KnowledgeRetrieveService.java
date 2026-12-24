package com.maxkb4j.chat.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ApplicationApiKeyDTO;
import com.maxkb4j.application.service.IApplicationApiKeyApi;
import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.knowledge.dto.KnowledgeSimple;
import com.maxkb4j.knowledge.service.IKnowledgeApi;
import com.maxkb4j.knowledge.service.IRetrieveApi;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 知识库对外检索接口（REST），对应 Python 的 retrieve_view。
 * <p>鉴权、Origin 校验、请求体限制与错误结构与 {@link KnowledgeMcpService} 保持一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeRetrieveService {

    private static final int MAX_BODY_SIZE = 65536;
    private static final int MAX_QUERY_TEXT_LENGTH = 8000;
    private static final int MAX_QUERY_IMAGE_COUNT = 10;
    private static final int DEFAULT_TOP_NUMBER = 5;
    private static final int MAX_TOP_NUMBER = 50;
    private static final String DEFAULT_SEARCH_MODE = "embedding";
    private static final Set<String> SEARCH_MODES = Set.of("embedding", "keywords", "blend");
    private static final Set<String> ALLOWED_FIELDS =
            Set.of("query_text", "image_list", "top_number", "similarity", "search_mode");

    private final IApplicationApiKeyApi applicationApiKeyApi;
    private final IKnowledgeApi knowledgeApi;
    private final IRetrieveApi retrieveApi;

    public record RetrieveResult(int status, HttpHeaders headers, Object body) {
    }

    public RetrieveResult retrieve(HttpServletRequest request, String knowledgeId) {
        try {
            checkOrigin(request);
            String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
            authenticate(authorization);
            KnowledgeSimple knowledge = authorizeExternal(knowledgeId);
            JSONObject data = readJson(request);

            Map<String, Object> output = doRetrieve(knowledge, data);
            // 检索可能包含耗时的向量/模型调用，返回前再次校验凭据与知识库发布状态
            authenticate(authorization);
            authorizeExternal(knowledgeId);
            return new RetrieveResult(200, headers(200), output);
        } catch (RetrievalException e) {
            return errorResponse(e.code, e.getMessage(), e.status);
        } catch (JSONException | IllegalArgumentException e) {
            return errorResponse("invalid_request", "Invalid retrieval request.", 400);
        } catch (Exception e) {
            log.error("Knowledge retrieval failed: {}", e.getMessage(), e);
            return errorResponse("retrieval_failed", "Knowledge retrieval failed.", 503);
        }
    }

    private Map<String, Object> doRetrieve(KnowledgeSimple knowledge, JSONObject data) {
        checkFields(data);
        String queryText = readQueryText(data);
        JSONArray imageList = readImageList(data);
        if (imageList != null && !imageList.isEmpty()) {
            throw new RetrievalException("invalid_request",
                    "Image retrieval is not supported by this implementation.", 400);
        }
        if (!StringUtils.hasText(queryText)) {
            throw new IllegalArgumentException("query_text or image_list is required.");
        }
        int topNumber = readTopNumber(data);
        float similarity = readSimilarity(data);
        String searchMode = readSearchMode(data);

        KnowledgeSetting setting = new KnowledgeSetting();
        setting.setTopN(topNumber);
        setting.setSimilarity(similarity);
        // Python blend 对应 Java 的 hybrid，keywords 在 Java 中同名
        setting.setSearchMode("blend".equals(searchMode) ? "hybrid" : searchMode);
        setting.setMaxParagraphCharNumber(MAX_QUERY_TEXT_LENGTH);
        setting.setRerankEnable(false);
        setting.setFallbackEnable(false);

        List<ParagraphRagVO> paragraphs = retrieveApi.paragraphSearch(
                queryText, List.of(knowledge.getId()), List.of(), setting, topNumber);

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("knowledge_id", knowledge.getId());
        output.put("hits", paragraphs.stream().map(paragraph -> toHit(knowledge, paragraph)).toList());
        return output;
    }

    private Map<String, Object> toHit(KnowledgeSimple knowledge, ParagraphRagVO paragraph) {
        Map<String, Object> hit = new LinkedHashMap<>();
        hit.put("knowledge_type", paragraph.getKnowledgeType() != null
                ? paragraph.getKnowledgeType() : knowledge.getType());
        hit.put("paragraph_id", paragraph.getId());
        hit.put("document_id", paragraph.getDocumentId());
        hit.put("title", paragraph.getTitle());
        hit.put("content", truncate(paragraph.getContent(), MAX_QUERY_TEXT_LENGTH));
        hit.put("similarity", score(paragraph.getSimilarity()));

        Map<String, Object> citation = new LinkedHashMap<>();
        citation.put("knowledge_id", paragraph.getKnowledgeId() != null
                ? paragraph.getKnowledgeId() : knowledge.getId());
        citation.put("knowledge_name", paragraph.getKnowledgeName() != null
                ? paragraph.getKnowledgeName() : knowledge.getName());
        citation.put("document_id", paragraph.getDocumentId());
        citation.put("document_name", paragraph.getDocumentName() == null ? "" : paragraph.getDocumentName());
        citation.put("paragraph_id", paragraph.getId());
        hit.put("citation", citation);
        return hit;
    }

    private void checkFields(JSONObject data) {
        if (data == null) {
            throw new IllegalArgumentException("Request body must be a JSON object.");
        }
        for (String key : data.keySet()) {
            if (!ALLOWED_FIELDS.contains(key)) {
                throw new IllegalArgumentException("Invalid or unknown fields.");
            }
        }
    }

    private String readQueryText(JSONObject data) {
        if (!data.containsKey("query_text")) {
            return "";
        }
        Object value = data.get("query_text");
        if (!(value instanceof String text)) {
            throw new IllegalArgumentException("query_text must be a string.");
        }
        String queryText = text.trim();
        if (queryText.length() > MAX_QUERY_TEXT_LENGTH) {
            throw new IllegalArgumentException("query_text is too long.");
        }
        return queryText;
    }

    private JSONArray readImageList(JSONObject data) {
        if (!data.containsKey("image_list")) {
            return null;
        }
        Object value = data.get("image_list");
        if (!(value instanceof JSONArray imageList)) {
            throw new IllegalArgumentException("image_list must be an array.");
        }
        if (imageList.size() > MAX_QUERY_IMAGE_COUNT) {
            throw new IllegalArgumentException("image_list is too long.");
        }
        return imageList;
    }

    private int readTopNumber(JSONObject data) {
        if (!data.containsKey("top_number")) {
            return DEFAULT_TOP_NUMBER;
        }
        int topNumber = readInteger(data.get("top_number"), "top_number");
        if (topNumber < 1 || topNumber > MAX_TOP_NUMBER) {
            throw new IllegalArgumentException("top_number must be between 1 and 50.");
        }
        return topNumber;
    }

    private float readSimilarity(JSONObject data) {
        if (!data.containsKey("similarity")) {
            return 0f;
        }
        Object value = data.get("similarity");
        if (value instanceof Boolean || !(value instanceof Number number)) {
            throw new IllegalArgumentException("similarity must be a number.");
        }
        float similarity = number.floatValue();
        if (!Float.isFinite(similarity) || similarity < 0f || similarity > 1f) {
            throw new IllegalArgumentException("similarity must be between 0 and 1.");
        }
        return similarity;
    }

    private String readSearchMode(JSONObject data) {
        if (!data.containsKey("search_mode")) {
            return DEFAULT_SEARCH_MODE;
        }
        Object value = data.get("search_mode");
        if (!(value instanceof String searchMode) || !SEARCH_MODES.contains(searchMode)) {
            throw new IllegalArgumentException("Invalid search_mode.");
        }
        return searchMode;
    }

    private int readInteger(Object value, String field) {
        if (value instanceof Boolean || !(value instanceof Number number)) {
            throw new IllegalArgumentException(field + " must be an integer.");
        }
        double numberValue = number.doubleValue();
        if (!Double.isFinite(numberValue) || numberValue != Math.rint(numberValue)
                || numberValue < Integer.MIN_VALUE || numberValue > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(field + " must be an integer.");
        }
        return (int) numberValue;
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

    private ApplicationApiKeyDTO authenticate(String authorization) {
        if (!StringUtils.hasText(authorization)) {
            throw new RetrievalException("authentication_required", "A chat user API key is required.", 401);
        }
        String[] parts = authorization.trim().split("\\s+");
        if (parts.length != 2 || !"bearer".equalsIgnoreCase(parts[0])
                || parts[1].length() < 16 || parts[1].length() > 1024) {
            throw new RetrievalException("invalid_api_key", "Invalid API key.", 401);
        }
        ApplicationApiKeyDTO apiKey = applicationApiKeyApi.getBySecretKey(parts[1]);
        if (apiKey == null || !Boolean.TRUE.equals(apiKey.getIsActive())) {
            throw new RetrievalException("invalid_api_key", "Invalid API key.", 401);
        }
        return apiKey;
    }

    private KnowledgeSimple authorizeExternal(String knowledgeId) {
        KnowledgeSimple knowledge = knowledgeApi.getSimpleKnowledgeById(knowledgeId);
        if (knowledge == null || !knowledgeApi.isExternalServiceEnabled(knowledgeId)) {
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

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private double score(Double value) {
        if (value == null || !Double.isFinite(value)) {
            return 0.0;
        }
        return value;
    }

    private RetrieveResult errorResponse(String code, String message, int status) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", Map.of("code", code, "message", message));
        return new RetrieveResult(status, headers(status), body);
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
