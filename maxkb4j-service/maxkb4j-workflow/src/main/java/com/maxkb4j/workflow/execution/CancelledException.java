package com.maxkb4j.workflow.execution;

/**
 * 执行被取消时抛出，由节点模板方法捕获并以 CANCELLED 收口。
 *
 * <p>取消是控制流而非故障：节点在长耗时操作中应周期性调用
 * {@code checkCancelled()}，或在异步回调里检查执行信号。</p>
 */
public class CancelledException extends RuntimeException {

    public CancelledException() {
        super("workflow execution cancelled");
    }
}
