package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 开始节点：把工作流级参数拆成本节点输出变量与全局/会话变量。
 *
 * <p>工作流参数由调用方在启动执行时组装，引擎不直接依赖应用层的 DTO。
 * 标准全局变量（时间、会话标识、对话用户、历史上下文、表单数据）在此写入
 * {@code global} 作用域，前端用 {@code global.xxx} 引用。</p>
 */
public class StartNode extends WorkflowNode {

    /** 全局变量中当前时间的键。 */
    private static final String TIME = ChatField.TIME;
    /** 全局变量中历史上下文的键。 */
    private static final String HISTORY_CONTEXT = ChatField.HISTORY_CONTEXT;
    /** 节点配置中全局变量声明的键。 */
    private static final String GLOBAL_FIELDS = ChatField.GLOBAL_FIELDS;
    /** 节点配置中会话变量声明的键。 */
    private static final String CHAT_FIELDS = ChatField.CHAT_FIELDS;
    /** 声明的变量缺省值。 */
    private static final String NONE = Defaults.NONE;

    public StartNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Map<String, Object> parameters = scope().parameters();

        scope().write(NodeField.QUESTION, parameters.get(NodeField.QUESTION));
        scope().write(NodeField.IMAGE, parameters.get(ParamField.IMAGE_LIST));
        scope().write(NodeField.DOCUMENT, parameters.get(ParamField.DOCUMENT_LIST));
        scope().write(NodeField.AUDIO, parameters.get(ParamField.AUDIO_LIST));
        scope().write(NodeField.OTHER, parameters.get(ParamField.OTHER_LIST));

        detail().put(NodeField.QUESTION, parameters.get(NodeField.QUESTION));
        detail().put(NodeField.IMAGE_LIST, parameters.get(ParamField.IMAGE_LIST));
        detail().put(NodeField.DOCUMENT_LIST, parameters.get(ParamField.DOCUMENT_LIST));
        detail().put(NodeField.AUDIO_LIST, parameters.get(ParamField.AUDIO_LIST));
        detail().put(NodeField.OTHER_LIST, parameters.get(ParamField.OTHER_LIST));

        writeStandardGlobals(parameters);
        echoDeclaredFields(GLOBAL_FIELDS, WorkflowContext.GLOBAL);
        echoDeclaredFields(CHAT_FIELDS, WorkflowContext.CHAT);
    }

    private void writeStandardGlobals(Map<String, Object> parameters) {
        scope().writeTo(WorkflowContext.GLOBAL, TIME,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        scope().writeTo(WorkflowContext.GLOBAL, HISTORY_CONTEXT, parameters.get(ParamField.HISTORY_CHAT_RECORD));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_ID, parameters.get(ParamField.CHAT_ID));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_ID, parameters.get(ParamField.CHAT_USER_ID));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_TYPE, parameters.get(ParamField.CHAT_USER_TYPE));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER, parameters.get(ParamField.CHAT_USER));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_GROUP, parameters.get(ParamField.CHAT_USER_GROUP));

        Object formData = parameters.get(FormField.FORM_DATA);
        if (formData instanceof Map<?, ?> formDataMap) {
            formDataMap.forEach((key, value) ->
                    scope().writeTo(WorkflowContext.GLOBAL, String.valueOf(key), value));
        }
    }

    /**
     * 把节点配置里声明的变量按当前取值回填到详情，供前端展示。
     * 声明对象来自图定义，这里复制后再写，避免污染图上数据。
     */
    private void echoDeclaredFields(String configKey, String scopeName) {
        List<Map<String, Object>> declared = declaredFields(configKey);
        if (declared.isEmpty()) {
            return;
        }
        List<Map<String, Object>> resolved = new ArrayList<>(declared.size());
        for (Map<String, Object> field : declared) {
            Map<String, Object> copy = new LinkedHashMap<>(field);
            Object key = copy.get(CommonField.VALUE);
            if (key != null) {
                Object value = scope().readFrom(scopeName, key.toString());
                copy.put(CommonField.KEY, key);
                copy.put(CommonField.VALUE, value == null ? NONE : value);
            }
            resolved.add(copy);
        }
        detail().put(configKey, resolved);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> declaredFields(String configKey) {
        Object config = scope().properties().get(NodeField.CONFIG);
        if (!(config instanceof Map<?, ?> configMap)) {
            return List.of();
        }
        Object fields = configMap.get(configKey);
        if (!(fields instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .filter(Map.class::isInstance)
                .map(item -> (Map<String, Object>) item)
                .toList();
    }
}
