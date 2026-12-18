package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.util.MessageConverter;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.oss.service.IOssFileApi;
import com.maxkb4j.tool.service.IToolFormatterService;
import com.maxkb4j.tool.service.IToolProviderService;
import com.maxkb4j.workflow.context.HistoryResolver;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.StreamingModelNode;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.ToolProvider;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 智能聊天节点：流式调用大模型，支持系统提示词、历史对话、多模态图片与工具调用。
 */
public class AiChatNode extends StreamingModelNode {

    private final IToolProviderService toolProviderService;

    public AiChatNode(LfNode definition, NodeScope scope,
                      IModelProviderApi modelProviderApi,
                      IToolProviderService toolProviderService,
                      IToolFormatterService toolFormatterService,
                      IOssFileApi ossFileApi) {
        super(definition, scope, modelProviderApi, toolFormatterService, ossFileApi);
        this.toolProviderService = toolProviderService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        String userPrompt = scope().renderPrompt(params.getPrompt());
        String systemPrompt = scope().renderPrompt(params.getSystem());
        List<ChatMessage> historyMessages = HistoryResolver.resolve(
                scope(), params.getDialogueNumber(), params.getDialogueType(), id());
        List<Content> contents = buildImageContents(params.getImageList());

        recordPromptDetails(systemPrompt, historyMessages, userPrompt, contents);

        ModelConfig modelConfig = resolveModelConfig(params);
        List<ToolProvider> toolProviders = toolProviderService.getToolProviders(
                params.getToolIds() == null ? List.of() : params.getToolIds(),
                params.getApplicationIds() == null ? List.of() : params.getApplicationIds());
        Assistant assistant = buildAssistant(modelConfig, systemPrompt, historyMessages, toolProviders);

        TokenStream tokenStream = assistant.chatStream(userPrompt, contents);
        StreamOptions options = StreamOptions.of(
                Boolean.TRUE.equals(params.getIsResult()),
                resolveReasoningContentEnable(params.getModelSetting()),
                Boolean.TRUE.equals(params.getToolOutputEnable()));

        writeOutcome(consume(tokenStream, options));
    }

    /**
     * 记录本轮实际发给模型的上下文，供调试与对话日志展示。
     */
    private void recordPromptDetails(String systemPrompt, List<ChatMessage> historyMessages,
                                     String userPrompt, List<Content> contents) {
        List<JSONObject> question = new ArrayList<>(MessageConverter.resetContents(contents));
        question.add(new JSONObject(Map.of("type", "text", "text", userPrompt)));
        detail().put(ChatField.SYSTEM, systemPrompt);
        detail().put(ChatField.HISTORY_MESSAGE, MessageConverter.formatHistoryMessages(historyMessages));
        detail().put(NodeField.QUESTION, question);
    }

    /**
     * 智能聊天节点参数。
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
        private Boolean toolOutputEnable;
        private List<String> toolIds;
        private List<String> applicationIds;
        private List<String> imageList;
    }
}
