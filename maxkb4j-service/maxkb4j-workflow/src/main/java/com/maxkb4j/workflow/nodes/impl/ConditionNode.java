package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.workflow.compare.ConditionEvaluator;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ConditionNodeParams;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.util.List;

import static com.maxkb4j.workflow.consts.WorkflowConstants.MessageCode;

/**
 * 条件节点：按分支顺序求值，命中第一个满足条件的分支并沿其锚点继续。
 *
 * <p>分支锚点为 {@code {nodeId}_{branchId}_right}。最后一个分支通常是兜底的
 * 「否则」分支，因此分支列表为空时视为无匹配并报错，而不是静默走成功锚点。</p>
 */
public class ConditionNode extends WorkflowNode {

    public ConditionNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        ConditionNodeParams params = scope().params(ConditionNodeParams.class);
        List<ConditionNodeParams.Branch> branches = params == null ? null : params.getBranch();
        ConditionNodeParams.Branch hit = firstMatch(branches);
        if (hit == null) {
            throw new ApiException(MessageCode.CONDITION_NO_MATCH);
        }

        scope().write(NodeField.BRANCH_NAME_SNAKE, hit.getType());
        detail().put(NodeField.BRANCH_ID_SNAKE, hit.getId());
        detail().put(NodeField.BRANCH_NAME_SNAKE, hit.getType());

        complete(NodeStatus.SUCCESS, List.of(branchAnchor(hit.getId())), null, null);
    }

    private ConditionNodeParams.Branch firstMatch(List<ConditionNodeParams.Branch> branches) {
        if (branches == null) {
            return null;
        }
        for (ConditionNodeParams.Branch branch : branches) {
            if (ConditionEvaluator.assertion(scope(), branch.getCondition(), branch.getConditions())) {
                return branch;
            }
        }
        return null;
    }
}
