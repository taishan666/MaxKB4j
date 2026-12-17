package com.maxkb4j.workflow.nodes.impl;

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
    private static final String TIME = "time";
    /** 全局变量中历史上下文的键。 */
    private static final String HISTORY_CONTEXT = "historyContext";
    /** 节点配置中全局变量声明的键。 */
    private static final String GLOBAL_FIELDS = "globalFields";
    /** 节点配置中会话变量声明的键。 */
    private static final String CHAT_FIELDS = "chatFields";
    /** 声明的变量缺省值。 */
    private static final String NONE = "None";

    public StartNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Map<String, Object> parameters = scope().parameters();

        scope().write("question", parameters.get("question"));
        scope().write("image", parameters.get("image_list"));
        scope().write("document", parameters.get("document_list"));
        scope().write("audio", parameters.get("audio_list"));
        scope().write("other", parameters.get("other_list"));

        detail().put("question", parameters.get("question"));
        detail().put("imageList", parameters.get("image_list"));
        detail().put("documentList", parameters.get("document_list"));
        detail().put("audioList", parameters.get("audio_list"));
        detail().put("otherList", parameters.get("other_list"));

        writeStandardGlobals(parameters);
        echoDeclaredFields(GLOBAL_FIELDS, WorkflowContext.GLOBAL);
        echoDeclaredFields(CHAT_FIELDS, WorkflowContext.CHAT);
    }

    private void writeStandardGlobals(Map<String, Object> parameters) {
        scope().writeTo(WorkflowContext.GLOBAL, TIME,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        scope().writeTo(WorkflowContext.GLOBAL, HISTORY_CONTEXT, parameters.get("history_chat_record"));
        scope().writeTo(WorkflowContext.GLOBAL, "chatId", parameters.get("chat_id"));
        scope().writeTo(WorkflowContext.GLOBAL, "chatUserId", parameters.get("chat_user_id"));
        scope().writeTo(WorkflowContext.GLOBAL, "chatUserType", parameters.get("chat_user_type"));
        scope().writeTo(WorkflowContext.GLOBAL, "chatUser", parameters.get("chat_user"));
        scope().writeTo(WorkflowContext.GLOBAL, "chatUserGroup", parameters.get("chat_user_group"));

        Object formData = parameters.get("form_data");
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
            Object key = copy.get("value");
            if (key != null) {
                Object value = scope().readFrom(scopeName, key.toString());
                copy.put("key", key);
                copy.put("value", value == null ? NONE : value);
            }
            resolved.add(copy);
        }
        detail().put(configKey, resolved);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> declaredFields(String configKey) {
        Object config = scope().properties().get("config");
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
