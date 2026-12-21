package com.maxkb4j.knowledge.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Map;

/**
 * 知识库外部检索服务设置返回值，字段名与 MaxKB 保持一致。
 *
 * @author tarzan
 */
@Data
public class ExternalServiceVO {

    private Boolean enabled;

    @JsonProperty("api_url")
    private String apiUrl;

    @JsonProperty("api_example")
    private String apiExample;

    @JsonProperty("mcp_url")
    private String mcpUrl;

    @JsonProperty("mcp_config")
    private Map<String, Object> mcpConfig;
}
