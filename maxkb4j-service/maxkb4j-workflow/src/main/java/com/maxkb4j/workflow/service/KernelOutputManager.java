package com.maxkb4j.workflow.service;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.vo.Answer;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.model.IWorkflowOutputManager;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 工作流输出：把执行结果整理成应用层需要的答案列表与运行时详情。
 */
public final class KernelOutputManager implements IWorkflowOutputManager {

    /** 详情中承载运行时节点 id 的键，详情以它为键存成对象。 */
    private static final String RUNTIME_NODE_ID = RuntimeDetailField.RUNTIME_NODE_ID;

    private final Execution execution;

    public KernelOutputManager(Execution execution) {
        this.execution = execution;
    }

    @Override
    public List<Answer> getAnswers(String chatRecordId) {
        List<Answer> answers = new ArrayList<>();
        for (WorkflowNode node : execution.executedNodes()) {
            answers.addAll(node.answers(chatRecordId));
        }
        return answers;
    }

    @Override
    public JSONObject runtimeDetails() {
        JSONObject details = new JSONObject(true);
        for (Map<String, Object> detail : execution.details()) {
            Object runtimeNodeId = detail.get(RUNTIME_NODE_ID);
            details.put(runtimeNodeId == null ? "" : runtimeNodeId.toString(), new JSONObject(detail));
        }
        return details;
    }

    @Override
    public Map<String, Object> contextSnapshot() {
        return execution.context().snapshot();
    }
}
