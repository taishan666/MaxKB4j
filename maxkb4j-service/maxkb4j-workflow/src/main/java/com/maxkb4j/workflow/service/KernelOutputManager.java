package com.maxkb4j.workflow.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.vo.MessageContent;
import com.maxkb4j.common.util.AggregationManager;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.model.IWorkflowOutputManager;

import java.util.Map;

/**
 * 工作流输出：把执行结果整理成应用层需要的消息列表与运行时详情。
 */
public final class KernelOutputManager implements IWorkflowOutputManager {


    private final Execution execution;

    public KernelOutputManager(Execution execution) {
        this.execution = execution;
    }

    @Override
    public JSONArray messages(String chatId, String chatRecordId) {
        AggregationManager aggregation = new AggregationManager();
        for (Content content : execution.contents()) {
            aggregation.aggregate(ChatMessageAdapter.toContent(content, chatId, chatRecordId));
        }
        JSONArray messages = new JSONArray();
        for (MessageContent message : aggregation.getContents()) {
            if (NodeStatus.SUCCESS.name().equals(message.getStatus())) {
                messages.add(JSON.parseObject(JSON.toJSONString(message)));
            }
        }
        return messages;
    }

    @Override
    public JSONArray runtimeDetails() {
        JSONArray details = new JSONArray();
        for (Map<String, Object> detail : execution.details()) {
            details.add(new JSONObject(detail));
        }
        return details;
    }

    @Override
    public JSONObject contextSnapshot() {
        return new JSONObject(execution.context().snapshot());
    }
}
