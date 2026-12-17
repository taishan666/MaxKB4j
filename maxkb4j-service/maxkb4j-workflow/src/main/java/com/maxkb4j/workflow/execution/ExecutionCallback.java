package com.maxkb4j.workflow.execution;

import com.maxkb4j.workflow.message.Content;

/**
 * 执行回调，对应 Python 版 {@code workflow_manage.CallBack}。
 *
 * <p>引擎不直接持有任何输出通道，只通过本回调把内容块与结束事件交给调用方。
 * 循环节点与子应用节点正是靠实现本接口把子执行的输出转发并改写 position。</p>
 */
public interface ExecutionCallback {

    /**
     * 节点产出一个内容块。
     */
    void onNext(Execution execution, Content content);

    /**
     * 执行收敛。保证有且只有一次调用。
     *
     * @param error 首个未被捕获的节点异常；无异常时为 null
     */
    void onComplete(Execution execution, Throwable error);

    /**
     * 丢弃所有事件的空回调。
     */
    static ExecutionCallback noop() {
        return new ExecutionCallback() {
            @Override
            public void onNext(Execution execution, Content content) {
            }

            @Override
            public void onComplete(Execution execution, Throwable error) {
            }
        };
    }
}
