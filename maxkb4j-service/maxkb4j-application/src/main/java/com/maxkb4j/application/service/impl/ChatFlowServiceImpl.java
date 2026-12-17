package com.maxkb4j.application.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatRecordInternalService;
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
    private final IApplicationChatRecordInternalService chatRecordService;

    @Override
    public ChatResponse chatMessage(ApplicationVO application, ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        LogicFlow logicFlow = LogicFlow.newInstance(application.getWorkFlow());
        WorkflowSpec.Builder spec = WorkflowSpec.application(logicFlow)
                .chatParams(chatParams)
                .chatState(chatState)
                .callback(callback);

        // 断点续跑：带回上一轮持久化的上下文快照与节点详情，上游输出、汇聚状态与已执行节点详情才得以延续
        if (chatParams.getPosition() != null) {
            JSONObject snapshot = chatRecordService.getWorkflowContext(
                    chatParams.getChatId(), chatParams.getChatRecordId());
            if (snapshot != null) {
                spec.contextSnapshot(snapshot);
            }
            spec.priorDetails(priorDetails(
                    chatRecordService.getRunDetails(chatParams.getChatId(), chatParams.getChatRecordId())));
        }

        IWorkflow workflow = workflowFactory.create(spec.build());
        workFlowActuator.execute(workflow);

        JSONObject details = workflow.output().runtimeDetails();
        //List<Answer> answerTextList = workflow.output().getAnswers(chatParams.getChatRecordId());
        ChatResponse response = new ChatResponse(List.of(), details);
        response.setWorkflowContext(workflow.output().contextSnapshot());
        return response;
    }

    /**
     * 持久化的详情以运行时节点 id 为键存成对象，这里还原成有序列表交给引擎合并。
     */
    private static List<Map<String, Object>> priorDetails(JSONObject persisted) {
        if (persisted == null || persisted.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> details = new ArrayList<>(persisted.size());
        for (String key : persisted.keySet()) {
            Object value = persisted.get(key);
            if (value instanceof Map<?, ?> detail) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) detail;
                details.add(typed);
            }
        }
        return details;
    }

}
