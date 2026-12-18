package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.util.MessageConverter;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.oss.service.IOssFileApi;
import com.maxkb4j.tool.service.IToolFormatterService;
import com.maxkb4j.workflow.context.HistoryResolver;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.StreamingModelNode;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.service.TokenStream;
import lombok.Data;

import java.util.List;

/**
 * 图片理解节点：流式调用多模态模型解读图片，不支持工具调用。
 */
public class ImageUnderstandNode extends StreamingModelNode {

    public ImageUnderstandNode(LfNode definition, NodeScope scope,
                               IModelProviderApi modelProviderApi,
                               IToolFormatterService toolFormatterService,
                               IOssFileApi ossFileApi) {
        super(definition, scope, modelProviderApi, toolFormatterService, ossFileApi);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        String userPrompt = scope().renderPrompt(params.getPrompt());
        String systemPrompt = scope().renderPrompt(params.getSystem());
        List<ChatMessage> historyMessages = HistoryResolver.resolve(
                scope(), params.getDialogueNumber(), params.getDialogueType(), id());
        List<Content> contents = buildImageContents(params.getImageList());

        detail().put(ChatField.SYSTEM, systemPrompt);
        detail().put(ChatField.HISTORY_MESSAGE, MessageConverter.formatHistoryMessages(historyMessages));
        detail().put(NodeField.QUESTION, userPrompt);
        detail().put(NodeField.HAS_IMAGES, !contents.isEmpty());

        ModelConfig modelConfig = resolveModelConfig(params);
        Assistant assistant = buildAssistant(modelConfig, systemPrompt, historyMessages, List.of());

        TokenStream tokenStream = assistant.chatStream(userPrompt, contents);
        StreamOptions options = StreamOptions.withoutTools(
                Boolean.TRUE.equals(params.getIsResult()),
                resolveReasoningContentEnable(params.getModelSetting()));

        writeOutcome(consume(tokenStream, options));
    }

    @Override
    protected void onImageContentsBuilt(List<?> imageFiles) {
        detail().put(NodeField.IMAGE_LIST, imageFiles);
    }

    /**
     * 图片理解节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private String system;
        private String prompt;
        private String dialogueType;
        private int dialogueNumber;
        private Boolean isResult;
        private JSONObject modelParamsSetting;
        private JSONObject modelSetting;
        private List<String> imageList;
    }
}
