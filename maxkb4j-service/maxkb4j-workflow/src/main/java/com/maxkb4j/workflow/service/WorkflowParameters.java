package com.maxkb4j.workflow.service;

import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatRecordDTO;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.workflow.model.KnowledgeParams;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作流参数组装：把应用层 DTO 摊平成引擎读取的参数表。
 *
 * <p>引擎内部只认 {@code Map<String, Object>}，不依赖应用层 DTO，
 * 因此应用层与知识库层的差异全部收敛在这里。</p>
 */
public final class WorkflowParameters {

    private WorkflowParameters() {
    }

    /**
     * 应用（聊天）工作流参数。
     */
    public static Map<String, Object> forChat(ChatParams chatParams, ChatState chatState) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("question", chatParams.getMessage() == null ? "" : chatParams.getMessage().getContent());
        parameters.put("image_list", chatParams.getImageList());
        parameters.put("document_list", chatParams.getDocumentList());
        parameters.put("audio_list", chatParams.getAudioList());
        parameters.put("other_list", chatParams.getOtherList());
        parameters.put("form_data", chatParams.getFormData());
        parameters.put("chat_id", chatParams.getChatId());
        parameters.put("chat_record_id", chatParams.getChatRecordId());
        parameters.put("chat_params", chatParams);
        parameters.put("chat_state", chatState);
        parameters.put("chat_user_id", chatState == null ? null : chatState.getChatUserId());
        parameters.put("chat_user_type", chatState == null ? null : chatState.getChatUserType());
        parameters.put("chat_user", chatState == null ? null : chatState.getChatUser());
        parameters.put("chat_user_group", chatState == null ? null : chatState.getChatUserGroup());
        parameters.put("history_chat_record", history(chatState));
        return parameters;
    }

    /**
     * 知识库工作流参数。
     */
    public static Map<String, Object> forKnowledge(KnowledgeParams knowledgeParams) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("action_id", knowledgeParams.getActionId());
        parameters.put("knowledge_id", knowledgeParams.getKnowledgeId());
        parameters.put("data_source", knowledgeParams.getDataSource());
        parameters.put("debug", knowledgeParams.isDebug());
        if (knowledgeParams.getKnowledgeBase() != null) {
            parameters.putAll(knowledgeParams.getKnowledgeBase());
        }
        return parameters;
    }

    /**
     * 历史对话摊平成 {@code {question, answer, node_details}}，
     * 供历史消息解析按整轮或按节点两种模式取用。
     */
    private static List<Map<String, Object>> history(ChatState chatState) {
        if (chatState == null || chatState.getHistoryChatRecords() == null) {
            return List.of();
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (ChatRecordDTO record : chatState.getHistoryChatRecords()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("question", record.getProblemText());
            item.put("answer", record.getAnswerText());
            item.put("node_details", record.getDetails());
            records.add(item);
        }
        return records;
    }
}
