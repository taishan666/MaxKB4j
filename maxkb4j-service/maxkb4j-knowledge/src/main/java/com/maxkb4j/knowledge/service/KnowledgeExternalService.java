package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.ExternalServiceSettingsDTO;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.vo.ExternalServiceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 知识库外部检索服务设置服务
 * 负责外部检索服务开关的查询与更新，并生成对外暴露的检索 API / MCP 接入信息
 *
 * @author tarzan
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeExternalService {

    /**
     * 开放接口前缀，与 MaxKB 的 CHAT_PATH 保持一致
     */
    private static final String CHAT_PATH = "/chat";
    private static final String TRANSPORT = "streamable_http";
    private static final String AUTHORIZATION = "Bearer <APPLICATION_API_KEY>";
    private static final String RETRIEVE_PAYLOAD = "{\"query_text\": \"如何使用知识库？\", \"image_list\": [], "
            + "\"top_number\": 5, \"similarity\": 0, \"search_mode\": \"embedding\"}";
    /**
     * shlex.quote 的安全字符集：命中则原样输出，否则整体加单引号
     */
    private static final String SHELL_SAFE_PATTERN = "[A-Za-z0-9_@%+=:,./-]+";

    private final IKnowledgeService knowledgeService;

    /**
     * 查询外部检索服务设置
     *
     * @param knowledgeId 知识库ID
     * @param baseUrl     当前请求的协议+域名(+上下文路径)
     */
    public ExternalServiceVO getSettings(String knowledgeId, String baseUrl) {
        KnowledgeEntity knowledge = getKnowledge(knowledgeId);
        return serviceSettings(knowledge.getId(), isEnabled(knowledge), baseUrl);
    }

    /**
     * 更新外部检索服务设置（仅允许修改 enabled，其余配置保持不变）
     */
    @Transactional(rollbackFor = Exception.class)
    public ExternalServiceVO updateSettings(String knowledgeId, ExternalServiceSettingsDTO dto, String baseUrl) {
        if (!dto.getUnknownFields().isEmpty()) {
            throw new ApiException("common.illegal.argument");
        }
        KnowledgeEntity knowledge = getKnowledge(knowledgeId);
        JSONObject externalService = knowledge.getExternalService() == null
                ? new JSONObject()
                : knowledge.getExternalService();
        externalService.put("enabled", dto.getEnabled());
        KnowledgeEntity update = new KnowledgeEntity();
        update.setId(knowledgeId);
        update.setExternalService(externalService);
        knowledgeService.updateById(update);
        return serviceSettings(knowledgeId, Boolean.TRUE.equals(dto.getEnabled()), baseUrl);
    }

    private KnowledgeEntity getKnowledge(String knowledgeId) {
        KnowledgeEntity knowledge = knowledgeService.getById(knowledgeId);
        if (knowledge == null) {
            throw new ApiException("knowledge.not.exists");
        }
        return knowledge;
    }

    private boolean isEnabled(KnowledgeEntity knowledge) {
        JSONObject externalService = knowledge.getExternalService();
        return externalService != null && externalService.getBooleanValue("enabled");
    }

    private ExternalServiceVO serviceSettings(String knowledgeId, boolean enabled, String baseUrl) {
        String prefix = baseUrl + CHAT_PATH + "/api/v3/knowledge/" + knowledgeId;
        String mcpUrl = prefix + "/mcp";
        String apiUrl = prefix + "/retrieve";

        Map<String, Object> connection = new LinkedHashMap<>();
        connection.put("url", mcpUrl);
        connection.put("transport", TRANSPORT);
        connection.put("headers", Map.of("Authorization", AUTHORIZATION));

        String apiExample = String.join(" \\\n  ",
                "curl -X POST " + shellQuote(apiUrl),
                "-H 'Content-Type: application/json'",
                "-H 'Authorization: " + AUTHORIZATION + "'",
                "-d " + shellQuote(RETRIEVE_PAYLOAD))
                + "\n# image_list: [{\"file_id\": \"<UPLOADED_IMAGE_UUID>\"}]";

        ExternalServiceVO vo = new ExternalServiceVO();
        vo.setEnabled(enabled);
        vo.setApiUrl(apiUrl);
        vo.setApiExample(apiExample);
        vo.setMcpUrl(mcpUrl);
        vo.setMcpConfig(Map.of("knowledge_" + knowledgeId, connection));
        return vo;
    }

    /**
     * 等价于 Python 的 shlex.quote：安全字符原样返回，其余用单引号包裹并转义内部单引号
     */
    private String shellQuote(String value) {
        if (value.matches(SHELL_SAFE_PATTERN)) {
            return value;
        }
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }
}
