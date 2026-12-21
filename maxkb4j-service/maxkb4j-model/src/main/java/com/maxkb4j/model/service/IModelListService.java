package com.maxkb4j.model.service;

import com.maxkb4j.model.dto.ModelListDTO;
import com.maxkb4j.model.vo.ModelInfo;

import java.util.List;

/**
 * 供应商模型列表查询服务。
 *
 * <p>内置列表查询（GET）与携带凭证的查询（POST）分离：带凭证的查询按
 * 「实时动态列表 → 缓存 → 内置兜底」取数，实时成功才按 url+key 更新缓存。</p>
 *
 * @author tarzan
 */
public interface IModelListService {

    /**
     * 内置模型列表查询。
     *
     * @param provider  供应商标识
     * @param modelType 模型类型，为空时返回全部类型
     * @param search    按模型名称/描述模糊过滤，可为空
     * @return 模型列表，供应商不存在时返回空列表
     */
    List<ModelInfo> modelList(String provider, String modelType, String search);

    /**
     * 携带凭证的模型列表查询。
     *
     * @param dto 查询入参
     * @return 模型列表
     */
    List<ModelInfo> modelList(ModelListDTO dto);
}
