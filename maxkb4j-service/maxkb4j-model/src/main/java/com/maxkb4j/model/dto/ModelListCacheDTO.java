package com.maxkb4j.model.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.maxkb4j.model.entity.ModelCredential;
import lombok.Data;

/**
 * 读取已缓存的官方模型列表入参。
 * <p>编辑场景传入 {@code modelId} 时，服务端改用模型存储的真实凭证计算缓存 key，
 * 避免接口返回的脱敏 apiKey 导致 key 不一致。</p>
 *
 * @author tarzan
 */
@Data
public class ModelListCacheDTO {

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
     * 已保存的模型 id，可为空
     */
    @JsonAlias("model_id")
    private String modelId;

    /**
     * 凭证（baseUrl / apiKey）
     */
    private ModelCredential credential;
}
