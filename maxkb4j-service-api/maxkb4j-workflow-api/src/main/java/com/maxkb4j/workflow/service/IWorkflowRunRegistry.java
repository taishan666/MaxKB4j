package com.maxkb4j.workflow.service;

/**
 * 运行中工作流注册表，供应用层按会话 id 取消正在执行的工作流。
 *
 * <p>对应 Python 版 {@code WorkflowRunRegistry.cancel_by_chat_id}：
 * 注册表只保存本进程内的执行实例，多实例部署时需由外层消息总线广播取消事件，
 * 各实例分别调用本接口。</p>
 */
public interface IWorkflowRunRegistry {

    /**
     * 向指定会话下所有正在运行的工作流发送取消信号。
     *
     * @param chatId 会话 id
     * @return 实际收到取消信号的工作流数量
     */
    int cancelByChatId(String chatId);
}
