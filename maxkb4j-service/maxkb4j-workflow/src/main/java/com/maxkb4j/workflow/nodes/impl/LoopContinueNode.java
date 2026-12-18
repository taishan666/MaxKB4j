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
 * 循环继续节点：条件满足时以 CONTINUE 信号收口，跳过本轮剩余节点直接进入下一轮。
 *
 * <p>信号只作用于本执行层，不会影响父工作流。</p>
 */
public class LoopContinueNode extends WorkflowNode {

    public LoopContinueNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        boolean isContinue = ConditionEvaluator.assertion(scope(), params.getCondition(), params.getConditionList());

        scope().write(LoopField.IS_CONTINUE, isContinue);
        detail().put(LoopField.IS_CONTINUE, isContinue);

        complete(NodeStatus.SUCCESS, null, null, isContinue ? Signal.CONTINUE : Signal.NONE);
    }

    /**
     * 循环继续节点参数。
     */
    @Data
    public static class Params {
        private String condition;
        private List<Condition> conditionList;
    }
}
