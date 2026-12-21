package com.maxkb4j.workflow.service;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.workflow.enums.ActionStatus;
import com.maxkb4j.workflow.enums.WorkflowMode;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.execution.WorkflowRunRegistry;
import com.maxkb4j.workflow.model.IWorkflow;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 工作流执行入口：启动执行并等待收敛。
 *
 * <p>知识库工作流额外把状态变更回调给知识库动作服务，由其持久化动作状态。</p>
 */
@Slf4j
@Component
public class WorkFlowActuator implements IWorkFlowActuator {

    /** 整条工作流的收敛超时。 */
    private static final long TIMEOUT_MINUTES = 30;

    private final Optional<KnowledgeWorkflowStateListener> stateListener;
    private final WorkflowRunRegistry runRegistry;

    public WorkFlowActuator(Optional<KnowledgeWorkflowStateListener> stateListener,
                            WorkflowRunRegistry runRegistry) {
        this.stateListener = stateListener;
        this.runRegistry = runRegistry;
    }

    @Override
    public void execute(IWorkflow workflow) {
        if (!(workflow instanceof KernelWorkflow kernel)) {
            throw new IllegalArgumentException("不支持的工作流实现: " + workflow.getClass().getName());
        }
        Execution execution = kernel.execution();
        Object chatId = execution.parameters().get(ParamField.CHAT_ID);
        String chatIdValue = chatId == null ? null : chatId.toString();
        runRegistry.register(chatIdValue, execution);
        try {
            executeInternal(kernel, execution);
        } finally {
            runRegistry.unregister(chatIdValue, execution);
        }
    }

    private void executeInternal(KernelWorkflow kernel, Execution execution) {
        boolean isKnowledge = kernel.getWorkflowMode() == WorkflowMode.KNOWLEDGE;
        if (isKnowledge) {
            notifyState(kernel, ActionStatus.STARTED);
        }

        if (kernel.startNodeIds().isEmpty()) {
            // 没有可执行节点时直接收敛，避免调用方无限等待
            execution.assertionEnd(null);
        } else {
            for (String startNodeId : kernel.startNodeIds()) {
                execution.run(startNodeId);
            }
        }
        execution.await(TIMEOUT_MINUTES, TimeUnit.MINUTES);

        if (isKnowledge) {
            notifyState(kernel, execution.error() == null ? ActionStatus.SUCCESS : ActionStatus.FAILURE);
        }
        if (execution.error() != null) {
            log.error("工作流执行失败: mode={}", kernel.getWorkflowMode(), execution.error());
        }
    }

    private void notifyState(KernelWorkflow workflow, ActionStatus status) {
        Object actionId = workflow.execution().parameters().get(ParamField.ACTION_ID);
        if (actionId == null) {
            return;
        }
        stateListener.ifPresent(listener ->
                listener.onStateChange(actionId.toString(), workflow.output().runtimeDetails(), status.name()));
    }
}
