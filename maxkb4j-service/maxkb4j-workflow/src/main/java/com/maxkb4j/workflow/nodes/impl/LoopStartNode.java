package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.LoopField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 循环开始节点：把本轮的迭代下标与元素写进循环体上下文。
 *
 * <p>下标与元素由循环节点在创建本轮子执行时放进执行参数。
 * 节点属性里声明的循环变量在此补默认值，保证循环体内引用得到。</p>
 */
public class LoopStartNode extends WorkflowNode {

    /** 循环变量未赋值时的占位。 */
    private static final String NONE = Defaults.NONE;
    /** 节点属性中循环变量声明的键名。 */
    private static final String LOOP_INPUT_FIELD_LIST = "loopInputFieldList";

    public LoopStartNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Object index = scope().parameter("index");
        Object item = scope().parameter(LoopField.ITEM);

        scope().write("index", index == null ? 0 : index);
        scope().write(LoopField.ITEM, item == null ? NONE : item);
        detail().put(LoopField.CURRENT_INDEX, index == null ? 0 : index);
        detail().put(LoopField.CURRENT_ITEM, item == null ? NONE : item);

        List<Map<String, Object>> declared = declareLoopVariables();
        if (!declared.isEmpty()) {
            detail().put(LOOP_INPUT_FIELD_LIST, declared);
        }
    }

    /**
     * 为声明的循环变量补默认值，并把当前取值回填到详情。
     * 声明对象来自图定义，这里复制后再写，避免污染图上数据。
     */
    private List<Map<String, Object>> declareLoopVariables() {
        JSONArray declared = scope().properties().getJSONArray(LOOP_INPUT_FIELD_LIST);
        if (declared == null || declared.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> resolved = new ArrayList<>(declared.size());
        for (int i = 0; i < declared.size(); i++) {
            JSONObject field = declared.getJSONObject(i);
            if (field == null) {
                continue;
            }
            Map<String, Object> copy = new LinkedHashMap<>(field);
            String key = field.getString("field");
            if (key != null) {
                Object current = scope().readFrom(WorkflowContext.LOOP, key);
                if (current == null) {
                    scope().writeTo(WorkflowContext.LOOP, key, NONE);
                    current = NONE;
                }
                copy.put(CommonField.VALUE, current);
            }
            resolved.add(copy);
        }
        return resolved;
    }
}
