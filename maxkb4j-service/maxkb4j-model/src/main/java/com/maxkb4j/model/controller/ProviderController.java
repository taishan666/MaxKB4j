package com.maxkb4j.model.controller;

import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.model.cache.BaseModelListCache;
import com.maxkb4j.model.dto.ModelListCacheDTO;
import com.maxkb4j.model.dto.ModelListDTO;
import com.maxkb4j.model.entity.ModelCredential;
import com.maxkb4j.model.entity.ModelEntity;
import com.maxkb4j.model.form.BaseField;
import com.maxkb4j.model.enums.ModelType;
import com.maxkb4j.model.provider.AbsModelProvider;
import com.maxkb4j.model.registry.ModelProviderRegistry;
import com.maxkb4j.model.service.IModelListService;
import com.maxkb4j.model.service.IModelService;
import com.maxkb4j.model.vo.ModelInfo;
import com.maxkb4j.model.vo.ModelProviderInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.maxkb4j.model.consts.ModelConstants.*;

/**
 * Model Provider Controller
 * Provides APIs for querying provider and model information
 */
@Slf4j
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class ProviderController {

    private final ModelProviderRegistry providerRegistry;
    private final IModelService modelService;
    private final IModelListService modelListService;
    private final BaseModelListCache baseModelListCache;

    @SaCheckPerm(PermissionEnum.MODEL_READ)
    @GetMapping(ApiPath.PROVIDER)
    public R<List<ModelProviderInfo>> provider(String modelType) {
        if (StringUtils.isBlank(modelType)) {
            return R.data(providerRegistry.getProviderInfos());
        }
        List<ModelProviderInfo> list = providerRegistry.all().stream()
                .filter(rp -> rp.provider().isSupport(ModelType.getByKey(modelType)))
                .map(rp -> new ModelProviderInfo(rp.key(), rp.name(), rp.icon()))
                .toList();
        return R.data(list);
    }


    @GetMapping(ApiPath.PROVIDER_MODEL_TYPE_LIST)
    public R<List<KeyAndValue>> modelTypeList(String provider) {
        AbsModelProvider modelProvider = providerRegistry.get(provider);
        if (modelProvider == null) {
            return R.data(List.of());
        }
        List<ModelInfo> modelInfos = modelProvider.getModelList();
        Map<ModelType, List<ModelInfo>> map = modelInfos.stream().collect(Collectors.groupingBy(ModelInfo::getModelType));
        Set<ModelType> keys = map.keySet();
        List<KeyAndValue> list = ModelType.getModelTypeList().stream().filter(keys::contains).map(e -> new KeyAndValue(e.getName(), e.getKey())).toList();
        return R.data(list);
    }

    @GetMapping(ApiPath.PROVIDER_MODEL_FORM)
    public R<List<BaseField>> modelForm(String provider, String modelType, String modelName) {
        AbsModelProvider modelProvider = providerRegistry.get(provider);
        if (modelProvider == null) {
            return R.data(List.of());
        }
        return R.data(modelProvider.getModelCredential().toForm());
    }


    @GetMapping(ApiPath.PROVIDER_MODEL_PARAMS_FORM)
    public R<List<BaseField>> modelParamsForm(String provider, String modelType, String modelName) {
        AbsModelProvider modelProvider = providerRegistry.get(provider);
        if (modelProvider == null) {
            return R.data(List.of());
        }
        ModelInfo modelInfo = modelProvider.getModelInfo(ModelType.getByKey(modelType), modelName);
        if (modelInfo == null || modelInfo.getModelParams() == null) {
            return R.data(modelProvider.getModelParamsForm(modelType));
        }
        return R.data(modelInfo.getModelParams().toForm());
    }


    /**
     * 内置模型列表查询。
     */
    @GetMapping(ApiPath.PROVIDER_MODEL_LIST)
    public R<List<ModelInfo>> modelList(String provider, String modelType, String search) {
        return R.data(modelListService.modelList(provider, modelType, search));
    }

    /**
     * 携带凭证的模型列表查询，走 POST 避免 apiKey 出现在 URL/访问日志中。
     * <p>取数顺序：实时动态列表 → 缓存 → 内置兜底；实时成功才按 url+key 更新缓存。</p>
     */
    @SaCheckPerm(PermissionEnum.MODEL_READ)
    @PostMapping(ApiPath.PROVIDER_MODEL_LIST)
    public R<List<ModelInfo>> modelListWithCredential(@RequestBody ModelListDTO dto) {
        return R.data(modelListService.modelList(dto));
    }

    /**
     * 按 url+key 读取已缓存的官方模型列表，未命中返回空数组。
     * <p>编辑场景传入 modelId 时，使用模型存储的真实凭证计算缓存 key，
     * 避免接口返回的脱敏 apiKey 导致 key 不一致；读取失败时回退请求中的凭证。</p>
     */
    @SaCheckPerm(PermissionEnum.MODEL_READ)
    @PostMapping(ApiPath.PROVIDER_MODEL_LIST_CACHE)
    public R<List<ModelInfo>> modelListCache(@RequestBody ModelListCacheDTO dto) {
        String provider = dto.getProvider();
        String modelType = dto.getModelType();
        ModelCredential credential = dto.getCredential();
        if (StringUtils.isNotBlank(dto.getModelId())) {
            try {
                ModelEntity model = modelService.getModelById(dto.getModelId());
                if (model != null) {
                    credential = model.getCredential();
                    provider = model.getProvider();
                    modelType = model.getModelType();
                }
            } catch (Exception e) {
                log.warn("读取模型[{}]真实凭证失败，回退使用请求中的凭证", dto.getModelId(), e);
            }
        }
        return R.data(baseModelListCache.get(provider, modelType, credential));
    }

}