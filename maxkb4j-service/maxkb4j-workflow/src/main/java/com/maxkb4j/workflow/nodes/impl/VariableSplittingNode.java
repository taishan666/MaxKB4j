package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Defaults;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONPath;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 变量拆分节点：用 JSONPath 从结构化输入里取出若干字段。
 *
 * <p>输入是字符串时先尝试解析成 JSON 对象；解析失败只记日志，
 * 后续 JSONPath 取不到值时按占位值输出，不中断工作流。</p>
 */
@Slf4j
public class VariableSplittingNode extends WorkflowNode {

    /** 取不到值时的占位。 */
    private static final String NONE = Defaults.NONE;

    public VariableSplittingNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        Object input = scope().resolve(params.getInputVariable());
        if (input instanceof String text) {
            try {
                input = JSON.parseObject(text);
            } catch (Exception e) {
                log.error("变量拆分输入不是合法的 JSON 字符串: {}", text);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        List<Variable> variableList = params.getVariableList();
        if (variableList != null) {
            for (Variable variable : variableList) {
                Object value = JSONPath.eval(input, variable.getExpression());
                result.put(variable.getField(), value == null ? NONE : value);
            }
        }

        scope().write(NodeField.RESULT, result);
        scope().writeAll(result);
        detail().put(NodeField.REQUEST, JSON.toJSONString(input));
        detail().put(NodeField.RESULT, result);
    }

    /**
     * 变量拆分节点参数。
     */
    @Data
    public static class Params {
        private List<String> inputVariable;
        private List<Variable> variableList;
    }

    /**
     * 一个拆分规则：{@code expression} 的取值写入 {@code field}。
     */
    @Data
    public static class Variable {
        private String field;
        private String label;
        private String expression;
    }
}
