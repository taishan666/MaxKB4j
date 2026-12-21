package com.maxkb4j.workflow.execution;

import com.maxkb4j.workflow.service.IWorkflowRunRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内工作流运行注册表，按会话 id 维护正在执行的 {@link Execution}。
 *
 * <p>对应 Python 版 {@code WorkflowRunRegistry}：注册与注销由执行入口成对调用，
 * 取消时直接向执行实例写入 {@code CANCELLED} 信号，由引擎传播到所有在途节点。</p>
 */
@Slf4j
@Component
public class WorkflowRunRegistry implements IWorkflowRunRegistry {

    private final Map<String, Set<Execution>> runningByChat = new ConcurrentHashMap<>();

    /**
     * 登记一次正在执行的会话工作流。chatId 为空（如知识库工作流）时不登记。
     */
    public void register(String chatId, Execution execution) {
        if (chatId == null || chatId.isBlank() || execution == null) {
            return;
        }
        runningByChat.computeIfAbsent(chatId, key -> ConcurrentHashMap.newKeySet()).add(execution);
    }

    /**
     * 注销一次执行，无论成功、失败还是取消都应调用。
     */
    public void unregister(String chatId, Execution execution) {
        if (chatId == null || execution == null) {
            return;
        }
        Set<Execution> executions = runningByChat.get(chatId);
        if (executions == null) {
            return;
        }
        executions.remove(execution);
        if (executions.isEmpty()) {
            runningByChat.remove(chatId, executions);
        }
    }

    @Override
    public int cancelByChatId(String chatId) {
        if (chatId == null || chatId.isBlank()) {
            return 0;
        }
        Set<Execution> executions = runningByChat.get(chatId);
        if (executions == null || executions.isEmpty()) {
            log.info("取消请求未找到运行中的工作流, chatId={}", chatId);
            return 0;
        }
        int cancelled = 0;
        for (Execution execution : Set.copyOf(executions)) {
            try {
                execution.cancel();
                cancelled++;
                log.info("已向工作流发送取消信号, chatId={}", chatId);
            } catch (Exception e) {
                log.error("取消工作流失败, chatId={}", chatId, e);
            }
        }
        return cancelled;
    }
}
