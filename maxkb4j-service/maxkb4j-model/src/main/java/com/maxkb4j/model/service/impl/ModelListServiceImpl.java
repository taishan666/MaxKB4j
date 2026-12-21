package com.maxkb4j.model.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.util.DataMaskUtil;
import com.maxkb4j.model.cache.BaseModelListCache;
import com.maxkb4j.model.dto.ModelListDTO;
import com.maxkb4j.model.entity.ModelCredential;
import com.maxkb4j.model.entity.ModelEntity;
import com.maxkb4j.model.enums.ModelType;
import com.maxkb4j.model.form.BaseField;
import com.maxkb4j.model.provider.AbsModelProvider;
import com.maxkb4j.model.registry.ModelProviderRegistry;
import com.maxkb4j.model.service.IModelListService;
import com.maxkb4j.model.service.IModelService;
import com.maxkb4j.model.vo.ModelInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.maxkb4j.model.consts.ModelConstants.CredentialField;

/**
 * 供应商模型列表查询服务实现。
 *
 * @author tarzan
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModelListServiceImpl implements IModelListService {

    private final ModelProviderRegistry providerRegistry;
    private final IModelService modelService;
    private final BaseModelListCache baseModelListCache;

    @Override
    public List<ModelInfo> modelList(String provider, String modelType, String search) {
        AbsModelProvider modelProvider = providerRegistry.get(provider);
        if (modelProvider == null) {
            return List.of();
        }
        List<ModelInfo> modelInfos = modelProvider.getModelList();
        if (StringUtils.isNotBlank(modelType)) {
            modelInfos = modelInfos.stream()
                    .filter(modelInfo -> modelInfo.getModelType().getKey().equals(modelType))
                    .toList();
        }
        return filterBySearch(modelInfos, search);
    }

    @Override
    public List<ModelInfo> modelList(ModelListDTO dto) {
        AbsModelProvider modelProvider = requireProvider(dto.getProvider());
        ModelType modelType = requireModelType(modelProvider, dto.getModelType());
        ModelCredential credential = mergeCredential(dto);
        credential = restoreModelCredential(dto.getProvider(), dto.getModelType(), dto.getModelId(), credential);
        validateRequiredCredential(modelProvider, credential);

        if (!modelProvider.hasCredential(credential)) {
            // 未提供凭证：直接返回内置列表，无缓存语义
            return filterBySearch(modelProvider.getModelList(modelType, credential, true), dto.getSearch());
        }

        // 1) 实时动态列表（不带内置兜底）
        List<ModelInfo> liveList = modelProvider.getModelList(modelType, credential, false);
        if (!liveList.isEmpty()) {
            baseModelListCache.put(dto.getProvider(), dto.getModelType(), credential, liveList);
            return filterBySearch(liveList, dto.getSearch());
        }

        // 2) 实时无数据 → 读缓存
        List<ModelInfo> cachedList = baseModelListCache.get(dto.getProvider(), dto.getModelType(), credential);
        if (!cachedList.isEmpty()) {
            return filterBySearch(cachedList, dto.getSearch());
        }

        // 3) 缓存也没有 → 内置兜底
        return filterBySearch(modelProvider.getModelList(modelType, credential, true), dto.getSearch());
    }

    private AbsModelProvider requireProvider(String provider) {
        if (StringUtils.isBlank(provider)) {
            throw new ApiException("provider is required");
        }
        AbsModelProvider modelProvider = providerRegistry.get(provider);
        if (modelProvider == null) {
            throw new ApiException("provider is invalid");
        }
        return modelProvider;
    }

    private ModelType requireModelType(AbsModelProvider modelProvider, String modelType) {
        if (StringUtils.isBlank(modelType)) {
            throw new ApiException("model_type is required");
        }
        ModelType type = ModelType.getByKey(modelType);
        if (type == null || !modelProvider.isSupport(type)) {
            throw new ApiException("model_type is invalid");
        }
        return type;
    }

    /**
     * 合并凭证：请求中的 apiKey / apiBase 仅在凭证未填写对应字段时生效。
     */
    private ModelCredential mergeCredential(ModelListDTO dto) {
        ModelCredential source = dto.getCredential();
        ModelCredential credential = new ModelCredential();
        if (source != null) {
            credential.setBaseUrl(source.getBaseUrl());
            credential.setApiKey(source.getApiKey());
            credential.setModelPath(source.getModelPath());
            credential.setTokenizerPath(source.getTokenizerPath());
        }
        if (StringUtils.isNotBlank(dto.getApiKey()) && StringUtils.isBlank(credential.getApiKey())) {
            credential.setApiKey(dto.getApiKey());
        }
        if (StringUtils.isNotBlank(dto.getApiBase()) && StringUtils.isBlank(credential.getBaseUrl())) {
            credential.setBaseUrl(dto.getApiBase());
        }
        return credential;
    }

    /**
     * 用已保存模型的真实凭证替换编辑表单中未改动的脱敏字段。
     * <p>仅当请求中的 API 地址与已保存地址一致时才还原，避免用旧凭证查询新地址。</p>
     */
    private ModelCredential restoreModelCredential(String provider, String modelType, String modelId,
                                                   ModelCredential credential) {
        if (StringUtils.isBlank(modelId)) {
            return credential;
        }
        try {
            ModelEntity model = modelService.getModelById(modelId);
            if (model == null
                    || !Objects.equals(provider, model.getProvider())
                    || !Objects.equals(modelType, model.getModelType())) {
                return credential;
            }
            ModelCredential source = model.getCredential();
            if (source == null) {
                return credential;
            }
            if (!Objects.equals(normalizeEndpoint(credential.getBaseUrl()), normalizeEndpoint(source.getBaseUrl()))) {
                return credential;
            }
            if (StringUtils.isNotBlank(source.getApiKey())
                    && Objects.equals(credential.getApiKey(), DataMaskUtil.maskApiKey(source.getApiKey()))) {
                credential.setApiKey(source.getApiKey());
            }
            return credential;
        } catch (Exception e) {
            log.warn("还原模型[{}]真实凭证失败，使用请求中的凭证", modelId, e);
            return credential;
        }
    }

    /**
     * 按供应商自己的凭证表单校验模型列表查询所需的必填参数。
     */
    private void validateRequiredCredential(AbsModelProvider modelProvider, ModelCredential credential) {
        List<String> missingFields = new ArrayList<>();
        for (BaseField field : modelProvider.getModelCredential().toForm()) {
            if (!Boolean.TRUE.equals(field.getRequired())
                    || StringUtils.isNotBlank(credentialValue(credential, field.getField()))) {
                continue;
            }
            missingFields.add(fieldLabel(field));
        }
        if (!missingFields.isEmpty()) {
            throw new ApiException("The following fields are required: " + String.join(", ", missingFields));
        }
    }

    private String credentialValue(ModelCredential credential, String field) {
        if (field == null) {
            return null;
        }
        return switch (field) {
            case CredentialField.BASE_URL -> credential.getBaseUrl();
            case CredentialField.API_KEY -> credential.getApiKey();
            case CredentialField.MODEL_PATH -> credential.getModelPath();
            case CredentialField.TOKENIZER_PATH -> credential.getTokenizerPath();
            default -> null;
        };
    }

    private String fieldLabel(BaseField field) {
        Object label = field.getLabel();
        if (label instanceof JSONObject jsonObject) {
            Object text = jsonObject.get("label");
            return text != null ? String.valueOf(text) : field.getField();
        }
        return label != null ? String.valueOf(label) : field.getField();
    }

    private String normalizeEndpoint(String url) {
        return url == null ? "" : url.trim().replaceAll("/+$", "");
    }

    private List<ModelInfo> filterBySearch(List<ModelInfo> modelList, String search) {
        if (StringUtils.isBlank(search)) {
            return modelList;
        }
        String keyword = search.trim().toLowerCase();
        return modelList.stream()
                .filter(modelInfo -> containsIgnoreCase(modelInfo.getName(), keyword)
                        || containsIgnoreCase(modelInfo.getDesc(), keyword))
                .toList();
    }

    private boolean containsIgnoreCase(String value, String keyword) {
        return value != null && value.toLowerCase().contains(keyword);
    }
}
