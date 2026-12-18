package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.VariableField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import com.maxkb4j.common.cache.ChatInfoStore;
import com.maxkb4j.common.domain.dto.ChatInfo;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.ValueType;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 变量赋值节点：把值写入全局 / 会话 / 循环作用域。
 *
 * <p>会话变量除了写进上下文，还要同步到会话缓存，否则下一轮对话读不到。</p>
 */
public class VariableAssignNode extends WorkflowNode {

    private static final String FIELDS = NodeField.FIELDS;
    private static final String SOURCE = NodeField.SOURCE;
    private static final String REFERENCE = VariableField.REFERENCE;
    private static final String VALUE = CommonField.VALUE;
    private static final String NAME = CommonField.NAME;
    private static final String INPUT_VALUE = VariableField.INPUT_VALUE;
    private static final String OUTPUT_VALUE = VariableField.OUTPUT_VALUE;
    private static final String CHAT_ID = ChatField.CHAT_ID;

    private final ChatInfoStore chatInfoStore;

    public VariableAssignNode(LfNode definition, NodeScope scope, ChatInfoStore chatInfoStore) {
        super(definition, scope);
        this.chatInfoStore = chatInfoStore;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        List<Map<String, Object>> variableList = params == null ? null : params.getVariableList();
        List<Map<String, Object>> resultList = new ArrayList<>();

        if (variableList != null) {
            for (Map<String, Object> variable : variableList) {
                assign(variable, resultList);
            }
        }

        detail().put("variableList", variableList);
        detail().put("resultList", resultList);
        scope().write("variableList", variableList);
        scope().write("resultList", resultList);
    }

    @SuppressWarnings("unchecked")
    private void assign(Map<String, Object> variable, List<Map<String, Object>> resultList) {
        if (variable == null) {
            return;
        }
        Object rawFields = variable.get(FIELDS);
        if (!(rawFields instanceof List<?> fields) || fields.size() < 2) {
            return;
        }
        String scopeName = String.valueOf(fields.getFirst());
        String varName = String.valueOf(fields.get(1));
        Object value = resolveValue(variable);
        String inputValue = referenceContent(fields);

        switch (scopeName) {
            case WorkflowContext.GLOBAL -> scope().writeTo(WorkflowContext.GLOBAL, varName, value);
            case WorkflowContext.LOOP -> scope().writeTo(WorkflowContext.LOOP, varName, value);
            case WorkflowContext.CHAT -> {
                scope().writeTo(WorkflowContext.CHAT, varName, value);
                syncChatVariable(varName, value);
            }
            default -> {
                return;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put(NAME, variable.get(NAME));
        result.put(INPUT_VALUE, inputValue);
        result.put(OUTPUT_VALUE, value);
        resultList.add(result);
    }

    @SuppressWarnings("unchecked")
    private Object resolveValue(Map<String, Object> variable) {
        if (ValueType.referencing.name().equals(variable.get(SOURCE))) {
            Object reference = variable.get(REFERENCE);
            if (reference instanceof List<?> list && list.size() >= 2) {
                return scope().resolve((List<String>) list);
            }
        }
        Object value = variable.get(VALUE);
        return scope().renderPrompt(String.valueOf(value));
    }

    private String referenceContent(List<?> fields) {
        List<String> reference = new ArrayList<>(fields.size());
        for (Object field : fields) {
            reference.add(String.valueOf(field));
        }
        Object resolved = scope().resolve(reference);
        return resolved == null ? "" : String.valueOf(resolved);
    }

    /**
     * 会话变量要落到会话缓存，跨轮对话才读得到。
     */
    private void syncChatVariable(String varName, Object value) {
        Object chatId = scope().readFrom(WorkflowContext.GLOBAL, CHAT_ID);
        if (!(chatId instanceof String id) || chatInfoStore == null) {
            return;
        }
        ChatInfo chatInfo = chatInfoStore.get(id);
        if (chatInfo != null && chatInfo.getChatVariables() != null) {
            chatInfo.getChatVariables().put(varName, value);
        }
    }

    /**
     * 变量赋值节点参数。
     */
    @Data
    public static class Params {
        private List<Map<String, Object>> variableList;
    }
}
