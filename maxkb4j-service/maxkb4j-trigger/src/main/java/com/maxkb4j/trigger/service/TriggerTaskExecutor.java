package com.maxkb4j.trigger.service;

import cn.hutool.core.util.IdUtil;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.TypeReference;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.common.constant.MessageType;
import com.maxkb4j.common.constant.ResourceType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.domain.vo.Answer;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.tool.dto.ToolDTO;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.tool.service.IToolService;
import com.maxkb4j.trigger.entity.EventTriggerTaskEntity;
import com.maxkb4j.trigger.entity.EventTriggerTaskRecordEntity;
import com.maxkb4j.trigger.enums.TaskState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

@Component
@RequiredArgsConstructor
@Slf4j
public class TriggerTaskExecutor {

    private final IEventTriggerTaskService eventTriggerTaskService;
    private final IEventTriggerTaskRecordService eventTriggerTaskRecordService;
    private final IApplicationChatService applicationChatService;
    private final IToolService toolService;
    private final IToolExecuteService toolExecuteService;

    /**
     * 执行触发器的所有关联任务
     */
    public void execute(String triggerId) {
        execute(triggerId, new JSONObject());
    }

    public void execute(String triggerId, JSONObject data) {
        if (StringUtils.isBlank(triggerId)) {
            return;
        }
        log.info("Executing trigger tasks for triggerId: {}", triggerId);
        LambdaQueryWrapper<EventTriggerTaskEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(EventTriggerTaskEntity::getTriggerId, triggerId);
        List<EventTriggerTaskEntity> tasks = eventTriggerTaskService.list(wrapper);
        if (tasks == null || tasks.isEmpty()) {
            log.info("No active tasks found for trigger: {}", triggerId);
            return;
        }
        for (EventTriggerTaskEntity task : tasks) {
            try {
                JSONObject parameter = task.getParameter();
                if (parameter != null) {
                    for (String key : parameter.keySet()) {
                        Object value = parameter.get(key);
                        if (value instanceof JSONObject) {
                            JSONObject fieldValue = parameter.getJSONObject(key);
                            if (fieldValue.containsKey("source")) {
                                String source = fieldValue.getString("source");
                                if ("reference".equals(source)) {
                                    List<String> reference = fieldValue.getObject("value", new TypeReference<List<String>>() {
                                    });
                                    if (reference != null && reference.size() >= 2) {
                                        parameter.put(key, data.get(reference.get(1)));
                                    } else {
                                        log.warn("Invalid reference configuration for key '{}': expected at least 2 elements, got {}", key, reference);
                                    }
                                } else {
                                    parameter.put(key, fieldValue.get("value"));
                                }
                            }
                        }
                    }
                }
                executeTask(task);
            } catch (Exception e) {
                log.error("Error executing task {} for trigger {}: {}",
                        task.getId(), triggerId, e.getMessage(), e);
            }
        }
    }

    private void executeTask(EventTriggerTaskEntity task) {
        long startTime = System.currentTimeMillis();
        String sourceType = task.getSourceType();
        try {
            if (ResourceType.APPLICATION.equals(sourceType)) {
                executeApplicationTask(task, startTime);
            } else if (ResourceType.TOOL.equals(sourceType)) {
                executeToolTask(task, startTime);
            } else {
                log.warn("Unknown source type: {}", sourceType);
            }
        } catch (Exception e) {
            float runTime = (System.currentTimeMillis() - startTime) / 1000f;
            saveRecord(task.getTriggerId(), task.getId(), sourceType, task.getSourceId(),
                    TaskState.FAILURE, runTime, buildErrorMeta(e));
            throw e;
        }
    }

    private void executeApplicationTask(EventTriggerTaskEntity task, long startTime) {
        String appId = task.getSourceId();
        JSONObject parameter = task.getParameter();
        String question = parameter != null ? parameter.getString("question") : null;
        if (StringUtils.isNotBlank(question)) {
            try {
                // 触发器是正式执行而非调试：只能跑已发布版本，未发布应用在此直接抛 application.not.published
                String chatId = applicationChatService.chatOpen(appId, false,"123456789");
                ChatParams chatParams = ChatParams.builder()
                        .message(InputMessage.builder().type(MessageType.QUESTION).content(question).build())
                        .chatId(chatId)
                        .build();
                ChatState chatState = ChatState.builder()
                        .appId(appId)
                        // 以触发器 id 作为稳定 chatUserId（任务在触发器编辑时会被删除重建，triggerId 才稳定）：
                        // 同一触发器的执行共享同一统计行，accessNum 每日上限对触发器生效，
                        // 也不会每次执行都新增统计行（客户数趋势虚高）
                        .chatUserId(task.getTriggerId())
                        .chatUserType(ChatUserType.SYSTEM_USER)
                        .source(ChatSource.TRIGGER)
                        .build();
                // 异步执行 LLM 会话，避免阻塞调度线程；添加超时保护
                AtomicReference<Throwable> chatError = new AtomicReference<>();
                CompletableFuture<ChatResponse> future = CompletableFuture.supplyAsync(
                        () -> applicationChatService.chatMessage(chatParams, chatState, errorCapturingCallback(chatError))
                );
                ChatResponse response;
                try {
                    // 调度任务最大等待 5 分钟，超时则放弃并记录
                    response = future.get(5, TimeUnit.MINUTES);
                } catch (TimeoutException e) {
                    log.warn("Application task timed out after 5 minutes: appId={}, chatId={}", appId, chatId);
                    future.cancel(true);
                    float runTime = (System.currentTimeMillis() - startTime) / 1000f;
                    saveRecord(task.getTriggerId(), task.getId(), ResourceType.APPLICATION, appId, TaskState.FAILURE, runTime, buildErrorMeta(e));
                    return;
                }
                float runTime = (System.currentTimeMillis() - startTime) / 1000f;
                // 访问超限、应用不存在等失败场景 chatMessage 只通过 callback.onError 报错并返回空 answers，
                // 因此成功必须同时满足「无错误回调」与「有回答」，否则失败会被记成 SUCCESS
                List<Answer> answers = response != null ? response.getAnswers() : null;
                boolean success = answers != null && !answers.isEmpty() && chatError.get() == null;
                TaskState state = success ? TaskState.SUCCESS : TaskState.FAILURE;
                JSONObject meta = (response != null && response.getRunDetails() != null) ? response.getRunDetails() : new JSONObject();
                if (!success && chatError.get() != null) {
                    meta.putAll(buildErrorMeta(chatError.get()));
                }
                saveRecord(task.getTriggerId(), task.getId(), ResourceType.APPLICATION, appId, state, runTime, meta);
                log.info("Application task executed: appId={}, chatId={}, state={}, runTime={}s",
                        appId, chatId, state, runTime);
            } catch (Exception e) {
                log.error("Failed to execute application task: appId={}, error={}", appId, e.getMessage(), e);
                float runTime = (System.currentTimeMillis() - startTime) / 1000f;
                saveRecord(task.getTriggerId(), task.getId(), ResourceType.APPLICATION, appId, TaskState.FAILURE, runTime, buildErrorMeta(e));
            }
        }
    }

    private void executeToolTask(EventTriggerTaskEntity task, long startTime) {
        String toolId = task.getSourceId();
        try {
            ToolDTO tool = toolService.getDtoById(toolId);
            JSONObject parameter = task.getParameter();
            Object response = toolExecuteService.httpOrCodeExecute(tool.getToolType(), tool.getCode(), tool.getInitParams(), parameter);
            float runTime = (System.currentTimeMillis() - startTime) / 1000f;
            TaskState state = (response != null) ? TaskState.SUCCESS : TaskState.FAILURE;
            JSONObject meta = new JSONObject();
            int status = response != null ? 200 : 500;
            meta.put("tool_call", Map.of("index", 1, "type", "tool-node", "status", status, "params", parameter != null ? parameter : Map.of(), "result", response != null ? response : ""));
            saveRecord(task.getTriggerId(), task.getId(), ResourceType.TOOL, toolId, state, runTime, meta);
            log.info("Tool task executed: toolId={}, state={}, runTime={}s", toolId, state, runTime);
        } catch (Exception e) {
            log.error("Failed to execute tool task: toolId={}, error={}", toolId, e.getMessage(), e);
            float runTime = (System.currentTimeMillis() - startTime) / 1000f;
            saveRecord(task.getTriggerId(), task.getId(), ResourceType.TOOL, toolId, TaskState.FAILURE, runTime, buildErrorMeta(e));
        }
    }

    private void saveRecord(String triggerId, String taskId, String sourceType, String sourceId,
                            TaskState state, float runTime, JSONObject meta) {
        try {
            EventTriggerTaskRecordEntity record = new EventTriggerTaskRecordEntity();
            record.setTriggerId(triggerId);
            record.setTriggerTaskId(taskId);
            record.setSourceType(sourceType);
            record.setSourceId(sourceId);
            record.setState(state.name());
            record.setRunTime(runTime);
            record.setTaskRecordId(IdUtil.simpleUUID());
            record.setMeta(meta);
            eventTriggerTaskRecordService.save(record);
        } catch (Exception e) {
            log.error("Failed to save task record: {}", e.getMessage(), e);
        }
    }

    private ResultCallback<ChatMessageVO> errorCapturingCallback(AtomicReference<Throwable> errorRef) {
        return new ResultCallback<>() {
            @Override
            public void onEvent(ChatMessageVO message) {
            }

            @Override
            public void onComplete() {
            }

            @Override
            public void onError(Throwable e) {
                errorRef.compareAndSet(null, e);
            }
        };
    }

    private JSONObject buildErrorMeta(Throwable e) {
        JSONObject meta = new JSONObject();
        meta.put("error", e.getMessage());
        meta.put("errorType", e.getClass().getSimpleName());
        return meta;
    }
}