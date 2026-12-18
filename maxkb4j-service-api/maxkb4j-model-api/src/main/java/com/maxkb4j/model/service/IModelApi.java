package com.maxkb4j.model.service;

import com.maxkb4j.model.enums.ModelType;

/**
 * Model service interface
 */
public interface IModelApi {

    String getSafeModelId(String modelId, ModelType modelType);
}
