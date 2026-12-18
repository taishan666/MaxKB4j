package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.util.MessageConverter;
import com.maxkb4j.core.assistant.IntentClassifyAssistant;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.core.util.MessageUtils;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.HistoryResolver;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.DialogueType;
import com.maxkb4j.workflow.enums.NodeStatus;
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

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.maxkb4j.workflow.consts.WorkflowConstants.MessageCode;

/**
 * 意图分类节点：让模型在给定选项里选出最匹配的一个，并沿对应分支继续。
 *
 * <p>模型只应回一个序号。解析不到合法序号时抛异常而不是写空分支 id——
 * 空 id 匹配不到任何边，会让所有下游被静默跳过、工作流无报错终止。</p>
 */
public class IntentClassifyNode extends WorkflowNode {

    private final IModelProviderApi modelProviderApi;

    public IntentClassifyNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        ChatModel chatModel = modelProviderApi.buildChatModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        Object query = scope().resolve(params.getContentList());
        String queryText = query == null ? "" : query.toString();

        List<Branch> branches = params.getBranch() == null ? List.of() : params.getBranch();
        Map<Integer, String> indexToBranchId = new LinkedHashMap<>();
        String options = buildOptions(indexToBranchId, branches);

        List<ChatMessage> historyMessages = HistoryResolver.resolve(
                scope(), params.getDialogueNumber(), DialogueType.WORK_FLOW.name(), id());
        detail().put(ChatField.HISTORY_MESSAGE, MessageConverter.formatHistoryMessages(historyMessages));

        IntentClassifyAssistant assistant = AiServiceFactory.builder(IntentClassifyAssistant.class)
                .chatModel(chatModel)
                .build();
        Result<String> result = assistant.route(options, MessageUtils.format(historyMessages), queryText);

        String branchId = resolveBranchId(indexToBranchId, parseChoices(result.content()));
        String category = branches.stream()
                .filter(branch -> branch.getId().equals(branchId))
                .map(Branch::getContent)
                .findFirst()
                .orElse("");

        detail().put(ChatField.SYSTEM, IntentClassifyAssistant.SYSTEM_MESSAGE);
        detail().put(NodeField.QUESTION, queryText);
        detail().put(NodeField.ANSWER, category);
        writeUsage(result.tokenUsage());

        scope().write(NodeField.BRANCH_ID_SNAKE, branchId);
        scope().write(NodeField.CATEGORY, category);
        scope().write(NodeField.REASON, "");

        complete(NodeStatus.SUCCESS, List.of(branchAnchor(branchId)), null, null);
    }

    /**
     * 把分支列表渲染成「序号: 描述」，并记录序号到分支 id 的映射。
     */
    private String buildOptions(Map<Integer, String> indexToBranchId, List<Branch> branches) {
        StringBuilder options = new StringBuilder();
        for (int index = 0; index < branches.size(); index++) {
            Branch branch = branches.get(index);
            if (branch.getId() == null || branch.getContent() == null || branch.getContent().isBlank()) {
                throw new IllegalArgumentException("意图分类分支缺少 id 或描述");
            }
            indexToBranchId.put(index, branch.getId());
            if (index > 0) {
                options.append("\n");
            }
            options.append(index).append(": ").append(branch.getContent());
        }
        return options.toString();
    }

    /**
     * 模型输出应只含一个序号；解析不出合法序号时按未命中处理。
     */
    private String resolveBranchId(Map<Integer, String> indexToBranchId, List<Integer> choices) {
        return choices.stream()
                .filter(indexToBranchId::containsKey)
                .map(indexToBranchId::get)
                .findFirst()
                .orElseThrow(() -> new ApiException(MessageCode.INTENT_NO_MATCH));
    }

    private List<Integer> parseChoices(String content) {
        if (content == null) {
            return List.of();
        }
        return Arrays.stream(content.split(","))
                .map(String::trim)
                .filter(choice -> !choice.isEmpty())
                .map(this::parseIntOrNull)
                .filter(Objects::nonNull)
                .toList();
    }

    private Integer parseIntOrNull(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return null;
        }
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
     * 意图分类节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private JSONObject modelParamsSetting;
        private List<String> contentList;
        private int dialogueNumber;
        private List<Branch> branch;
    }

    /**
     * 一个意图选项。
     */
    @Data
    public static class Branch {
        private String id;
        private String content;
    }
}
