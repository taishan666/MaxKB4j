package com.maxkb4j.workflow.nodes.impl;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeType;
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

    /** 基础节点上声明的用户输入字段列表键。 */
    private static final String USER_INPUT_FIELD_LIST = "userInputFieldList";
    /** 基础节点上声明的 API 输入字段列表键。 */
    private static final String API_INPUT_FIELD_LIST = "apiInputFieldList";
    /** 输入字段的变量名键（API 入参使用）。 */
    private static final String VARIABLE = "variable";
    /** 输入字段的字段名键（用户入参使用）。 */
    private static final String FIELD = "field";
    /** 历史记录中问题文本的候选键。 */
    private static final List<String> QUESTION_KEYS = List.of(NodeField.QUESTION, "problem_text", "problemText");
    /** 历史记录中回答文本的候选键。 */
    private static final List<String> ANSWER_KEYS = List.of(NodeField.ANSWER, "answer_text", "answerText");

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

        // 先写输入字段对应的全局变量（默认值 + 表单值），再写标准全局变量（同名时覆盖）
        writeInputGlobals(parameters);
        writeStandardGlobals(parameters);
        echoDeclaredFields(ChatField.GLOBAL_FIELDS, WorkflowContext.GLOBAL);
        echoDeclaredFields(ChatField.CHAT_FIELDS, WorkflowContext.CHAT);
    }

    /**
     * 把基础节点声明的输入字段写入全局变量：字段默认值打底，再用本次提交的表单值覆盖。
     * 用户入参字段先写，API 入参字段后写，同名时 API 覆盖；与 Python 版
     * {@code get_input_global_variable} 的合并顺序保持一致。
     */
    private void writeInputGlobals(Map<String, Object> parameters) {
        LfNode baseNode = findBaseNode();
        if (baseNode == null || baseNode.getProperties() == null) {
            return;
        }
        JSONObject properties = baseNode.getProperties();
        Map<String, Object> formData = formData(parameters);
        applyInputFields(properties.getJSONArray(USER_INPUT_FIELD_LIST), formData);
        applyInputFields(properties.getJSONArray(API_INPUT_FIELD_LIST), formData);
    }

    /**
     * 从图中找到基础节点（应用级输入字段声明在其 properties 上）。
     */
    private LfNode findBaseNode() {
        return scope().graph().nodes().stream()
                .filter(node -> NodeType.BASE.getKey().equals(node.getType()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 本次提交的表单数据；缺失时按空字典处理。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> formData(Map<String, Object> parameters) {
        Object value = parameters.get(FormField.FORM_DATA);
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    /**
     * 对一组输入字段：先写非 null 的默认值，再用表单中非 null 的值覆盖。
     * 与 Python 版一致，{@code false} / {@code 0} 等取值同样生效。
     *
     * @param fields   基础节点上的输入字段声明
     * @param formData 本次提交的表单数据
     */
    private void applyInputFields(JSONArray fields, Map<String, Object> formData) {
        if (fields == null || fields.isEmpty()) {
            return;
        }
        // 第一遍：默认值打底
        for (int i = 0; i < fields.size(); i++) {
            JSONObject field = fields.getJSONObject(i);
            if (field == null) {
                continue;
            }
            String key = fieldKey(field);
            Object defaultValue = field.get(CommonField.DEFAULT_VALUE);
            if (key != null && defaultValue != null) {
                scope().writeTo(WorkflowContext.GLOBAL, key, defaultValue);
            }
        }
        // 第二遍：表单值覆盖，仅当表单中该键的值非 null 时覆盖
        for (int i = 0; i < fields.size(); i++) {
            JSONObject field = fields.getJSONObject(i);
            if (field == null) {
                continue;
            }
            String key = fieldKey(field);
            if (key != null) {
                Object value = formData.get(key);
                if (value != null) {
                    scope().writeTo(WorkflowContext.GLOBAL, key, value);
                }
            }
        }
    }

    /**
     * 输入字段的全局变量名：API 入参取 {@code variable}，用户入参取 {@code field}。
     */
    private String fieldKey(JSONObject field) {
        String variable = field.getString(VARIABLE);
        return variable != null && !variable.isBlank() ? variable : field.getString(FIELD);
    }

    private void writeStandardGlobals(Map<String, Object> parameters) {
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.TIME,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.HISTORY_CONTEXT, historyContext(parameters));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_ID, parameters.get(ParamField.CHAT_ID));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_ID, parameters.get(ParamField.CHAT_USER_ID));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_TYPE, parameters.get(ParamField.CHAT_USER_TYPE));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER, parameters.get(ParamField.CHAT_USER));
        scope().writeTo(WorkflowContext.GLOBAL, ChatField.CHAT_USER_GROUP, parameters.get(ParamField.CHAT_USER_GROUP));
    }

    /**
     * 历史上下文：把历史对话记录摊平成 {@code [{question, answer}]}，与 Python 版
     * {@code [{"question": r.problem_text, "answer": r.answer_text} for r in history_chat_record]} 一致。
     * 参数缺失或非列表时按空列表处理；记录既支持已摊平的 Map（{@code question}/{@code answer}），
     * 也支持带 {@code problemText}/{@code answerText} 属性的对象。
     */
    private List<Map<String, Object>> historyContext(Map<String, Object> parameters) {
        Object value = parameters.get(ParamField.HISTORY_CHAT_RECORD);
        if (!(value instanceof List<?> records) || records.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> context = new ArrayList<>(records.size());
        for (Object record : records) {
            Map<?, ?> item = toMap(record);
            if (item == null) {
                continue;
            }
            Map<String, Object> turn = new LinkedHashMap<>();
            turn.put(NodeField.QUESTION, firstPresent(item, QUESTION_KEYS));
            turn.put(NodeField.ANSWER, firstPresent(item, ANSWER_KEYS));
            context.add(turn);
        }
        return context;
    }

    /**
     * 记录统一转成 Map 读取：Map 直接返回，其它对象交给 fastjson 序列化后取属性。
     */
    private Map<?, ?> toMap(Object record) {
        if (record instanceof Map<?, ?> map) {
            return map;
        }
        if (record == null) {
            return null;
        }
        Object converted = JSON.toJSON(record);
        return converted instanceof Map<?, ?> map ? map : null;
    }

    private Object firstPresent(Map<?, ?> item, List<String> keys) {
        for (String key : keys) {
            Object value = item.get(key);
            if (value != null) {
                return value;
            }
        }
        return null;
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
                copy.put(CommonField.VALUE, value == null ? Defaults.NONE : value);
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
