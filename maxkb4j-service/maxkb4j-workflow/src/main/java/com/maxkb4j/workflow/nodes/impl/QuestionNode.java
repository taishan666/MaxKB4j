package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.util.MessageConverter;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.core.langchain4j.AiChatMemory;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.HistoryResolver;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.DialogueType;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.Result;
import lombok.Data;

import java.util.List;

/**
 * 问题节点：非流式调用大模型生成内容。
 */
public class QuestionNode extends WorkflowNode {

    /** 全局作用域中会话 id 的键。 */
    private static final String CHAT_ID = ChatField.CHAT_ID;

    private final IModelProviderApi modelProviderApi;

    public QuestionNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        ChatModel chatModel = modelProviderApi.buildChatModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        // 缺省不携带历史，避免拆箱 NPE
        int dialogueNumber = params.getDialogueNumber() == null ? 0 : params.getDialogueNumber();
        List<ChatMessage> historyMessages = HistoryResolver.resolve(
                scope(), dialogueNumber, DialogueType.WORK_FLOW.name(), id());

        String question = scope().renderPrompt(params.getPrompt());
        String systemPrompt = scope().renderPrompt(params.getSystem());

        Object chatId = scope().readFrom(WorkflowContext.GLOBAL, CHAT_ID);
        Assistant assistant = AiServiceFactory.builder(Assistant.class)
                .systemMessage(systemPrompt)
                .chatMemory(AiChatMemory.withMessages(
                        chatId == null ? null : chatId.toString(), historyMessages))
                .chatModel(chatModel)
                .build();

        Result<String> result = assistant.chat(question);

        detail().put(ChatField.HISTORY_MESSAGE, MessageConverter.formatHistoryMessages(historyMessages));
        detail().put(ChatField.SYSTEM, systemPrompt);
        detail().put(NodeField.QUESTION, question);
        detail().put(NodeField.IS_RESULT, Boolean.TRUE.equals(params.getIsResult()));
        if (Boolean.TRUE.equals(params.getIsResult())) {
            detail().put(NodeField.ANSWER, result.content());
        }
        writeUsage(result.tokenUsage());

        scope().write(NodeField.ANSWER, result.content());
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
     * 问题节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private String system;
        private String prompt;
        private Integer dialogueNumber;
        private JSONObject modelParamsSetting;
        private Boolean isResult;
    }
}
