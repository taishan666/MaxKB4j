package com.maxkb4j.workflow.model;

import com.maxkb4j.workflow.enums.WorkflowMode;

/**
 * 工作流实例（契约层）。
 *
 * <p>外部模块只关心工作流类别与输出，具体执行由实现模块承担。
 * 实例由 {@link com.maxkb4j.workflow.service.WorkflowFactory} 构造，
 * 由 {@link com.maxkb4j.workflow.service.IWorkFlowActuator} 启动。</p>
 */
public interface IWorkflow {

    /**
     * 工作流类别。
     */
    WorkflowMode getWorkflowMode();

    /**
     * 输出访问器。
     */
    IWorkflowOutputManager output();
}
