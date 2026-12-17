package com.maxkb4j.workflow.signal;

/**
 * 控制流信号，对应 Python 版 {@code i_node.Signal}。
 *
 * <p>信号由节点在 {@code complete} 时显式携带，只作用于<b>当前执行层</b>：
 * 循环体是独立的 {@code Execution}，其 BREAK/CONTINUE 不会污染父工作流，
 * 只有循环节点在子执行完成回调里读取并决定向上传播什么。</p>
 */
public enum Signal {

    /** 无信号，按锚点继续派发后继节点。 */
    NONE,

    /** 跳出当前循环体。 */
    BREAK,

    /** 结束本轮循环，进入下一轮。 */
    CONTINUE,

    /** 等待用户提交表单/选择，当前执行层挂起。 */
    FORM,

    /** 执行被取消。 */
    CANCELLED
}
