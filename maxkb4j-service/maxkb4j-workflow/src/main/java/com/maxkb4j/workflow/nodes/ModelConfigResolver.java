package com.maxkb4j.workflow.nodes;
import com.maxkb4j.workflow.consts.WorkflowConstants.VariableField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;

/**
 * 模型配置解析：{@code modelIdType} 为引用时从上下文取值，否则用节点自身配置。
 */
public final class ModelConfigResolver {

    /** 模型 id 取自引用变量时的取值类型标记。 */
    private static final String MODEL_ID_TYPE_REFERENCE = VariableField.REFERENCE;

    private ModelConfigResolver() {
    }

    public static ModelConfig resolve(NodeScope scope, ModelAwareParams params) {
        String modelId = params.getModelId();
        JSONObject modelParamsSetting = params.getModelParamsSetting();
        if (MODEL_ID_TYPE_REFERENCE.equals(params.getModelIdType())) {
            ModelConfig referenced = ModelConfig.from(scope.resolve(params.getModelIdReference()));
            if (referenced != null) {
                modelId = referenced.getModelId();
                modelParamsSetting = referenced.getModelParamsSetting();
            }
        }
        ModelConfig resolved = new ModelConfig();
        resolved.setModelId(modelId);
        resolved.setModelParamsSetting(modelParamsSetting);
        return resolved;
    }
}
