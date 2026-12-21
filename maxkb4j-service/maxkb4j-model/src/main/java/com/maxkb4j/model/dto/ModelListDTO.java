package com.maxkb4j.model.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.maxkb4j.model.entity.ModelCredential;
import lombok.Data;

/**
 * 携带凭证查询模型列表入参（POST，避免 apiKey 出现在 URL/访问日志中）。
 *
 * @author tarzan
 */
@Data
public class ModelListDTO {

    /**
     * 供应商标识
     */
    private String provider;

    /**
     * 模型类型
     */
    @JsonAlias("model_type")
    private String modelType;

    /**
     * 已保存的模型 id，可为空；传入时用模型存储的真实凭证还原脱敏字段
     */
    @JsonAlias("model_id")
    private String modelId;

    /**
     * API KEY，凭证中未填写 apiKey 时使用
     */
    @JsonAlias("api_key")
    private String apiKey;

    /**
     * API 地址，凭证中未填写 baseUrl 时使用
     */
    @JsonAlias("api_base")
    private String apiBase;

    /**
     * 凭证
     */
    private ModelCredential credential;

    /**
     * 按模型名称/描述模糊过滤
     */
    private String search;
}
