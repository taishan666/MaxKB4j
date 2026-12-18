package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.LoopField;

import com.maxkb4j.workflow.compare.ConditionEvaluator;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.Condition;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;

import java.util.List;

/**
 * 循环跳出节点：条件满足时以 BREAK 信号收口，结束当前循环体。
 *
 * <p>信号只作用于本执行层——循环体是独立执行，跳出不会影响父工作流。
 * 条件不满足时正常走成功锚点继续本轮循环。</p>
 */
public class LoopBreakNode extends WorkflowNode {

    public LoopBreakNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        boolean isBreak = ConditionEvaluator.assertion(scope(), params.getCondition(), params.getConditionList());

        scope().write(LoopField.IS_BREAK, isBreak);
        detail().put(LoopField.IS_BREAK, isBreak);

        complete(NodeStatus.SUCCESS, null, null, isBreak ? Signal.BREAK : Signal.NONE);
    }

    /**
     * 循环跳出节点参数。
     */
    @Data
    public static class Params {
        private String condition;
        private List<Condition> conditionList;
    }
}
