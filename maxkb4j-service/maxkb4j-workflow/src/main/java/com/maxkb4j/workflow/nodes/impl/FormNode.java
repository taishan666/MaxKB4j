package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.FormContent;
import com.maxkb4j.workflow.message.Position;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 表单节点：向用户展示表单并等待提交。
 *
 * <p>未提交时以 FORM 信号收口——本执行层挂起等待用户输入，节点不算执行结束，
 * 因此不会放行下游的 AND 汇聚节点。已提交时把表单数据写进节点上下文供下游引用，
 * 并按成功锚点继续。</p>
 *
 * <p>提交与否由前端回传的暂停位置判定：位置指向本节点即为提交。
 * 提交后的回显块与首次的块共用同一个 {@code chunkId}，前端据此把原表单更新为已提交，
 * 避免刷新后又显示成未提交而被重复提交。</p>
 */
public class FormNode extends WorkflowNode {

    /** 表单配置取自引用变量。 */
    private static final String FORM_FIELD_TYPE_REFERENCING = FormField.FORM_FIELD_TYPE_REFERENCING;
    /** 选项列表取自引用变量。 */
    private static final String ASSIGNMENT_METHOD_REF = FormField.ASSIGNMENT_METHOD_REF;
    /** 默认值取自引用变量。 */
    private static final String DEFAULT_VALUE_ASSIGNMENT_METHOD_REF = FormField.ASSIGNMENT_METHOD_REF;
    /** 需要解析选项列表的选择器类型。 */
    private static final Set<String> SELECT_INPUT_TYPES = Set.of(
            FormField.InputType.SINGLE_SELECT, FormField.InputType.MULTI_SELECT,
            FormField.InputType.RADIO_CARD, FormField.InputType.RADIO_ROW, FormField.InputType.MULTI_ROW);
    /** 值为多选的类型。 */
    private static final Set<String> MULTI_SELECT_TYPES =
            Set.of(FormField.InputType.MULTI_SELECT, FormField.InputType.MULTI_ROW);
    /** JSON 输入类型。 */
    private static final String JSON_INPUT_TYPE = FormField.InputType.JSON_INPUT;
    /** 显隐条件值里的 {@code {{节点名.字段}}} 模板。 */
    private static final Pattern CONDITION_TEMPLATE = Pattern.compile("\\{\\{([^.\\s}]+)\\.([^.\\s}]+)\\}\\}");

    /** 执行参数中暂停位置的键。 */
    private static final String POSITION_PARAM = ParamField.POSITION;
    /** 执行参数中表单数据的键。 */
    private static final String FORM_DATA_PARAM = FormField.FORM_DATA;
    /** 执行参数中内容块 id 的键。 */
    private static final String CHUNK_ID_PARAM = ParamField.CHUNK_ID_CAMEL;

    /** 字段中需要渲染的文本键。 */
    private static final List<String> RENDERABLE_FIELD_KEYS = List.of("field", "label", CommonField.DEFAULT_VALUE);

    public FormNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);

        // 前端回传的暂停位置指向本节点即为提交
        Position position = positionParam();
        boolean isFormSubmit = position != null && id().equals(position.id());

        List<Map<String, Object>> formFieldList = resolveFieldList(params);
        String formContentFormat = renderOrRaw(params.getFormContentFormat());

        Map<String, Object> formData;
        boolean submitted;
        String chunkId;
        if (isFormSubmit) {
            formData = mapParam(FORM_DATA_PARAM);
            formData = formData == null ? new LinkedHashMap<>() : formData;
            submitted = true;
            // 复用前端传来的块 id，保证回显块能更新原表单
            chunkId = stringParam(CHUNK_ID_PARAM);
            if (chunkId == null) {
                chunkId = IdWorker.get32UUID();
            }
        } else {
            formData = params.getFormData();
            submitted = formData != null;
            chunkId = IdWorker.get32UUID();
        }

        if (submitted) {
            scope().write(FormField.FORM_DATA, formData);
            scope().writeAll(formData);
        }

        List<Map<String, Object>> resetFields = new ArrayList<>(formFieldList.size());
        for (Map<String, Object> field : formFieldList) {
            resetFields.add(resetField(field));
        }

        detail().put(FormField.IS_SUBMIT, submitted);
        detail().put(FormField.FORM_CONTENT_FORMAT, formContentFormat);
        detail().put(FormField.FORM_FIELD_LIST, resetFields);
        detail().put(FormField.FORM_DATA, scope().read(FormField.FORM_DATA));

        emit(new FormContent(chunkId, resetFields, formContentFormat, submitted,
                NodeStatus.SUCCESS, nodeInfo(), Position.of(id()), formData));

        complete(NodeStatus.SUCCESS, null, null, submitted ? Signal.NONE : Signal.FORM);
    }

    // ==================== 字段列表 ====================

    private List<Map<String, Object>> resolveFieldList(Params params) {
        if (FORM_FIELD_TYPE_REFERENCING.equals(params.getFormFieldType())) {
            return referenceFieldList(params.getFormFieldReference());
        }
        return toFieldList(params.getFormFieldList());
    }

    /**
     * 引用变量作为表单配置：支持字段列表或其 JSON 字符串，非字典项忽略。
     */
    private List<Map<String, Object>> referenceFieldList(List<String> reference) {
        if (reference == null || reference.size() < 2) {
            return List.of();
        }
        Object value = scope().resolve(reference);
        if (value instanceof String text) {
            try {
                value = JSON.parse(text);
            } catch (Exception e) {
                return List.of();
            }
        }
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return toFieldList(list);
    }

    private List<Map<String, Object>> toFieldList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> fields = new ArrayList<>(list.size());
        for (Object item : list) {
            Map<String, Object> field = asMutableMap(item);
            if (field != null) {
                fields.add(field);
            }
        }
        return fields;
    }

    // ==================== 字段重置 ====================

    /**
     * 渲染字段里的模板文本，并把选项列表、默认值、显隐条件里的引用替换成实际值。
     */
    private Map<String, Object> resetField(Map<String, Object> field) {
        for (String key : RENDERABLE_FIELD_KEYS) {
            Object value = field.get(key);
            switch (value) {
                case null -> {}
                case String text -> field.put(key, renderOrRaw(text));
                case Map<?, ?> ignored when "label".equals(key) -> field.put(key, renderLabel(value));
                default -> {
                }
            }
        }

        String inputType = stringOf(field.get("input_type"));
        // Set.of(...) 的 contains 不接受 null，字段未配 input_type 时直接跳过
        if (inputType != null && SELECT_INPUT_TYPES.contains(inputType)
                && ASSIGNMENT_METHOD_REF.equals(field.get("assignment_method"))) {
            List<String> optionRef = stringList(field.get("option_list"));
            if (optionRef != null && optionRef.size() >= 2) {
                List<Map<String, Object>> options = toFieldList(scope().resolve(optionRef));
                field.put("option_list", options);
                field.put(CommonField.DEFAULT_VALUE, defaultOption(options, inputType, field.get("value_field")));
            }
        }

        if (JSON_INPUT_TYPE.equals(inputType)
                && DEFAULT_VALUE_ASSIGNMENT_METHOD_REF.equals(field.get("default_value_assignment_method"))) {
            List<String> defaultRef = stringList(field.get(CommonField.DEFAULT_VALUE));
            if (defaultRef != null && defaultRef.size() >= 2) {
                field.put(CommonField.DEFAULT_VALUE, scope().resolve(defaultRef));
            }
        }

        resetVisibilityRules(field);
        return field;
    }

    /**
     * 标签可以是字符串，也可以是带 tooltip 的结构，两处文本都要渲染。
     */
    private Object renderLabel(Object value) {
        Map<String, Object> label = asMutableMap(value);
        if (label == null) {
            return value;
        }
        if (label.get("label") != null) {
            label.put("label", renderOrRaw(label.get("label")));
        }
        Map<String, Object> attrs = asMutableMap(label.get("attrs"));
        if (attrs != null && attrs.get("tooltip") != null) {
            attrs.put("tooltip", renderOrRaw(attrs.get("tooltip")));
            label.put("attrs", attrs);
        }
        return label;
    }

    /**
     * 选项默认值：优先取标记了 default 的项，没有则取第一项；多选类型返回列表。
     */
    private Object defaultOption(List<Map<String, Object>> options, String inputType, Object valueField) {
        try {
            if (options != null && !options.isEmpty()) {
                List<Object> defaults = new ArrayList<>();
                for (Map<String, Object> option : options) {
                    if (isTruthy(option.get("default"))) {
                        defaults.add(option.get(valueField));
                    }
                }
                boolean multi = MULTI_SELECT_TYPES.contains(inputType);
                if (defaults.isEmpty()) {
                    Object first = options.getFirst().get(valueField);
                    return multi ? List.of(first) : first;
                }
                return multi ? defaults : defaults.getFirst();
            }
        } catch (Exception e) {
            // 选项结构异常时按无默认值处理
        }
        return List.of();
    }

    /**
     * 显隐条件：左值取引用实际值，右值里的 {@code {{节点名.字段}}} 模板渲染成实际值。
     * 指向本节点的条件不解析左值，否则字段会被恒判为隐藏。
     */
    private void resetVisibilityRules(Map<String, Object> field) {
        Map<String, Object> rules = asMutableMap(field.get("visibility_rules"));
        if (rules == null || !(rules.get("conditions") instanceof List<?> conditions)) {
            return;
        }
        List<Object> resolved = new ArrayList<>(conditions.size());
        for (Object item : conditions) {
            Map<String, Object> condition = asMutableMap(item);
            if (condition == null) {
                resolved.add(item);
                continue;
            }
            List<String> conditionField = stringList(condition.get("field"));
            if (conditionField != null && conditionField.size() >= 2
                    && conditionField.get(0) != null && conditionField.get(1) != null) {
                if (!conditionField.getFirst().equals(id())) {
                    condition.put("_left", scope().resolve(conditionField));
                }
                if (condition.get(CommonField.VALUE) instanceof String text
                        && CONDITION_TEMPLATE.matcher(text).find()) {
                    condition.put(CommonField.VALUE, renderConditionValue(text));
                }
            }
            resolved.add(condition);
        }
        rules.put("conditions", resolved);
        field.put("visibility_rules", rules);
    }

    /**
     * 渲染条件值模板：定位字段归属后取上下文值；指向本节点或未声明的字段保持原样。
     */
    private String renderConditionValue(String value) {
        Matcher matcher = CONDITION_TEMPLATE.matcher(value);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String ownerId = scope().graph().fieldOwnerId(matcher.group(1), matcher.group(2));
            String replacement = matcher.group(0);
            if (ownerId != null && !ownerId.equals(id())) {
                Object resolved = scope().context().resolve(List.of(ownerId, matcher.group(2)));
                replacement = resolved == null ? "" : String.valueOf(resolved);
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    // ==================== 工具 ====================

    /**
     * 渲染模板；失败时按原字面量返回，避免配置里的特殊字符让整个节点失败。
     */
    private String renderOrRaw(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        try {
            return scope().renderPrompt(text);
        } catch (Exception e) {
            return text;
        }
    }

    private Map<String, Object> mapParam(String key) {
        Object value = scope().parameter(key);
        return value instanceof Map<?, ?> ? asMutableMap(value) : null;
    }

    private Position positionParam() {
        Object value = scope().parameter(POSITION_PARAM);
        return value instanceof Position position ? position : null;
    }

    private String stringParam(String key) {
        Object value = scope().parameter(key);
        return value == null ? null : String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMutableMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return new LinkedHashMap<>((Map<String, Object>) map);
        }
        return null;
    }

    private List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return null;
        }
        List<String> result = new ArrayList<>(list.size());
        for (Object item : list) {
            result.add(item == null ? null : String.valueOf(item));
        }
        return result;
    }

    private String stringOf(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean isTruthy(Object value) {
        return switch (value) {
            case null -> false;
            case Boolean bool -> bool;
            case String text -> !text.isEmpty() && !"false".equalsIgnoreCase(text);
            default -> true;
        };
    }

    /**
     * 表单节点参数。
     */
    @Data
    public static class Params {
        private String formFieldType;
        private List<String> formFieldReference;
        private JSONArray formFieldList;
        private String formContentFormat;
        private Map<String, Object> formData;
    }
}
