package com.maxkb4j.knowledge.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 知识库外部检索服务设置入参：仅允许修改 enabled，其余字段一律拒绝。
 *
 * @author tarzan
 */
@Data
public class ExternalServiceSettingsDTO {

    @NotNull(message = "启用状态不能为空")
    private Boolean enabled;

    /**
     * 收集请求体中的未知字段：与 MaxKB 的 StrictSerializer 一致，出现未知字段即视为非法入参，
     * 防止客户端误以为可以设置 authentication 等服务端维护的配置。
     */
    private final Map<String, Object> unknownFields = new LinkedHashMap<>();

    @JsonAnySetter
    public void putUnknownField(String name, Object value) {
        unknownFields.put(name, value);
    }
}
