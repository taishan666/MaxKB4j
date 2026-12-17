package com.maxkb4j.workflow.service;

import com.maxkb4j.workflow.enums.WorkflowMode;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.model.IWorkflow;
import com.maxkb4j.workflow.model.IWorkflowOutputManager;

import java.util.List;

/**
 * 工作流实例：持有一次执行的图、参数与执行器。
 *
 * <p>由 {@link WorkflowFactoryImpl} 构造，{@link WorkFlowActuator} 启动。</p>
 */
public final class KernelWorkflow implements IWorkflow {

    private final WorkflowMode mode;
    private final Execution execution;
    private final List<String> startNodeIds;
    private final IWorkflowOutputManager output;

    public KernelWorkflow(WorkflowMode mode, Execution execution, List<String> startNodeIds) {
        this.mode = mode;
        this.execution = execution;
        this.startNodeIds = startNodeIds;
        this.output = new KernelOutputManager(execution);
    }

    @Override
    public WorkflowMode getWorkflowMode() {
        return mode;
    }

    @Override
    public IWorkflowOutputManager output() {
        return output;
    }

    public Execution execution() {
        return execution;
    }

    public List<String> startNodeIds() {
        return startNodeIds;
    }
}
