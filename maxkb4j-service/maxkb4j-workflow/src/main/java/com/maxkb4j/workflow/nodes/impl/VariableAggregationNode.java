package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.VariableStrategy;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * 变量聚合节点：按策略把一组引用变量合并成每个分组的一个值。
 */
public class VariableAggregationNode extends WorkflowNode {

    /** 取第一个非空值。 */
    private static final String STRATEGY_FIRST_NON_NULL = VariableStrategy.FIRST_NON_NULL;
    /** 把所有值收集成列表。 */
    private static final String STRATEGY_VARIABLE_TO_JSON = VariableStrategy.VARIABLE_TO_JSON;
    /** 引用不完整时展示的节点名。 */
    private static final String UNKNOWN_NODE = "未知节点";

    private static final Map<String, Function<List<Variable>, Object>> STRATEGIES = Map.of(
            STRATEGY_FIRST_NON_NULL, VariableAggregationNode::firstNonNull,
            STRATEGY_VARIABLE_TO_JSON, VariableAggregationNode::collectAll);

    public VariableAggregationNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        String strategyName = params == null ? null : params.getStrategy();
        Function<List<Variable>, Object> strategy = STRATEGIES.get(strategyName);
        if (strategy == null) {
            throw new IllegalArgumentException("未知的变量聚合策略: " + strategyName);
        }

        List<Group> groupList = params.getGroupList();
        if (groupList != null) {
            for (Group group : groupList) {
                resolveVariables(group.getVariableList());
                Object value = strategy.apply(group.getVariableList() == null ? List.of() : group.getVariableList());
                group.setValue(value);
                scope().write(group.getField(), value);
            }
        }

        detail().put(NodeField.STRATEGY, strategyName);
        detail().put(NodeField.GROUP_LIST, groupList);
    }

    /**
     * 把每个引用解析成实际值，并回填节点名与字段名供前端展示。
     */
    private void resolveVariables(List<Variable> variableList) {
        if (variableList == null) {
            return;
        }
        for (Variable variable : variableList) {
            List<String> reference = variable.getVariable();
            if (reference == null || reference.size() < 2) {
                continue;
            }
            LfNode source = scope().graph().node(reference.getFirst());
            String nodeName = source == null ? null : WorkflowGraph.nodeName(source);
            variable.setNodeName(nodeName == null ? UNKNOWN_NODE : nodeName);
            variable.setField(reference.get(1));
            variable.setValue(scope().resolve(reference));
        }
    }

    private static Object firstNonNull(List<Variable> variableList) {
        return variableList.stream()
                .map(Variable::getValue)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static Object collectAll(List<Variable> variableList) {
        return variableList.stream().map(Variable::getValue).toList();
    }

    /**
     * 变量聚合节点参数。
     */
    @Data
    public static class Params {
        private String strategy;
        private List<Group> groupList;
    }

    /**
     * 一个聚合分组：把 {@code variableList} 合并成 {@code field}。
     */
    @Data
    public static class Group {
        private String id;
        private String label;
        private String field;
        private Object value;
        private List<Variable> variableList;
    }

    /**
     * 分组内的一个引用变量。
     */
    @Data
    public static class Variable {
        private String nodeName;
        private String field;
        private Object value;
        private List<String> variable;
    }
}
