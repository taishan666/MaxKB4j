package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.core.assistant.ParameterExtractionAssistant;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.Result;
import lombok.Data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 参数提取节点：让模型从输入里按声明的字段抽取结构化参数。
 */
public class ParameterExtractionNode extends WorkflowNode {

    private final IModelProviderApi modelProviderApi;

    public ParameterExtractionNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        ChatModel chatModel = modelProviderApi.buildChatModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        Object request = scope().resolve(params.getInputVariable());
        ParameterExtractionAssistant assistant = AiServiceFactory
                .builder(ParameterExtractionAssistant.class)
                .chatModel(chatModel)
                .build();

        Result<Map<String, Object>> result = assistant.extract(
                formatFields(params.getVariableList()), String.valueOf(request));

        // 模型未返回有效内容时以空结果兜底，避免下游 NPE
        Map<String, Object> arguments = result.content() == null ? new HashMap<>() : result.content();

        detail().put(NodeField.REQUEST, request);
        writeUsage(result.tokenUsage());

        scope().write(NodeField.RESULT, new JSONObject(arguments));
        scope().writeAll(arguments);
    }

    private String formatFields(List<Field> fields) {
        StringBuilder text = new StringBuilder();
        if (fields != null) {
            for (Field field : fields) {
                text.append("\n- ").append(field.getField())
                        .append("(").append(field.getLabel()).append(")");
            }
        }
        return text.toString();
    }

    private void writeUsage(TokenUsage tokenUsage) {
        if (tokenUsage == null) {
            return;
        }
        recordUsage(tokenUsage.inputTokenCount(), tokenUsage.outputTokenCount());
        detail().put(NodeField.MESSAGE_TOKENS, tokenUsage.inputTokenCount());
        detail().put(NodeField.ANSWER_TOKENS, tokenUsage.outputTokenCount());
    }

    /**
     * 参数提取节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private JSONObject modelParamsSetting;
        private List<String> inputVariable;
        private List<Field> variableList;
    }

    /**
     * 一个待提取的字段声明。
     */
    @Data
    public static class Field {
        private String field;
        private String label;
        private String parameterType;
        private String desc;
    }
}
