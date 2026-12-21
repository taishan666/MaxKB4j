package com.maxkb4j.application.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatRecordService;
import com.maxkb4j.application.service.IChatService;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.model.IWorkflow;
import com.maxkb4j.workflow.model.WorkflowSpec;
import com.maxkb4j.workflow.service.IWorkFlowActuator;
import com.maxkb4j.workflow.service.WorkflowFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Component("chatFlowServiceImpl")
public class ChatFlowServiceImpl implements IChatService {

    private final IWorkFlowActuator workFlowActuator;
    private final WorkflowFactory workflowFactory;
    private final IApplicationChatRecordService chatRecordService;

    @Override
    public ChatResponse chatMessage(ApplicationVO application, ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        return chatMessage(application.getWorkFlow(),chatParams,chatState,callback);
    }

    @Override
    public ChatResponse chatMessage(JSONObject workFlow, ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        LogicFlow logicFlow = LogicFlow.newInstance(workFlow);
        WorkflowSpec.Builder spec = WorkflowSpec.application(logicFlow)
                .chatParams(chatParams)
                .chatState(chatState)
                .callback(callback);

        // 断点续跑：带回上一轮持久化的上下文快照与节点详情，上游输出、汇聚状态与已执行节点详情才得以延续
        if (chatParams.getPosition() != null) {
            JSONObject snapshot = chatRecordService.getWorkflowContext(chatParams.getChatRecordId());
            if (snapshot != null) {
                spec.contextSnapshot(snapshot);
            }
            spec.priorDetails(priorDetails(chatRecordService.getRunDetails(chatParams.getChatRecordId())));
        }

        IWorkflow workflow = workflowFactory.create(spec.build());
        workFlowActuator.execute(workflow);
        return new ChatResponse(workflow.output().contextSnapshot(),
                workflow.output().messages(chatParams.getChatId(), chatParams.getChatRecordId()),
                workflow.output().runtimeDetails());
    }

    /**
     * 持久化的详情已是按执行顺序排列的数组，这里逐条还原成引擎合并所需的有序列表。
     */
    private static List<Map<String, Object>> priorDetails(JSONArray persisted) {
        if (persisted == null || persisted.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> details = new ArrayList<>(persisted.size());
        for (Object value : persisted) {
            if (value instanceof Map<?, ?> detail) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) detail;
                details.add(typed);
            }
        }
        return details;
    }

}
