package com.maxkb4j.workflow.compare;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.CompareOperator;
import com.maxkb4j.workflow.model.Condition;

import java.util.List;

/**
 * 分支条件求值，对应 Python 版 {@code compare.do_assertion}。
 *
 * <p>比较语义收敛在 {@link CompareOperator} 里，本类只负责取左值、渲染右值与短路组合。
 * 短路方向与 Python 一致：{@code and} 遇到第一个不满足即返回 false，
 * {@code or} 遇到第一个满足即返回 true；条件列表为空时 {@code and} 判真、{@code or} 判假。</p>
 */
public final class ConditionEvaluator {

    private static final String AND = "and";

    private ConditionEvaluator() {
    }

    /**
     * 判定一组条件是否满足。
     *
     * @param conditionType 组合逻辑：{@code and} / {@code or}
     * @param conditions    条件列表
     */
    public static boolean assertion(NodeScope scope, String conditionType, List<Condition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            return AND.equals(conditionType);
        }
        boolean shortCircuit = !AND.equals(conditionType);
        for (Condition condition : conditions) {
            if (matches(scope, condition) == shortCircuit) {
                return shortCircuit;
            }
        }
        return !shortCircuit;
    }

    private static boolean matches(NodeScope scope, Condition condition) {
        if (condition == null) {
            return false;
        }
        List<String> field = condition.getField();
        if (field == null || field.size() < 2) {
            return false;
        }
        CompareOperator operator = CompareOperator.fromCode(condition.getCompare());
        if (operator == null) {
            return false;
        }
        Object left = scope.resolve(field);
        Object right = renderValue(scope, condition.getValue());
        return operator.compare(left, right);
    }

    /**
     * 右值允许写模板变量；渲染失败时按原字面量比较，与 Python 版一致。
     */
    private static Object renderValue(NodeScope scope, String value) {
        if (value == null) {
            return null;
        }
        try {
            return scope.renderPrompt(value);
        } catch (Exception e) {
            return value;
        }
    }
}
