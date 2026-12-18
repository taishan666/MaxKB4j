package com.maxkb4j.workflow.service;

import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatRecordDTO;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChildNode;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.message.Position;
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
        parameters.put(NodeField.QUESTION, chatParams.getMessage() == null ? "" : chatParams.getMessage().getContent());
        parameters.put(ParamField.IMAGE_LIST, chatParams.getImageList());
        parameters.put(ParamField.DOCUMENT_LIST, chatParams.getDocumentList());
        parameters.put(ParamField.AUDIO_LIST, chatParams.getAudioList());
        parameters.put(ParamField.OTHER_LIST, chatParams.getOtherList());
        parameters.put(FormField.FORM_DATA, chatParams.getFormData());
        parameters.put(ParamField.CHAT_ID, chatParams.getChatId());
        parameters.put(ParamField.CHAT_RECORD_ID, chatParams.getChatRecordId());
        parameters.put(ParamField.CHUNK_ID_CAMEL, chatParams.getChunkId());
        parameters.put(ParamField.CHAT_USER_ID, chatState == null ? null : chatState.getChatUserId());
        parameters.put(ParamField.CHAT_USER_TYPE, chatState == null ? null : chatState.getChatUserType());
        parameters.put(ParamField.CHAT_USER, chatState == null ? null : chatState.getChatUser());
        parameters.put(ParamField.CHAT_USER_GROUP, chatState == null ? null : chatState.getChatUserGroup());
        parameters.put(ParamField.HISTORY_CHAT_RECORD, history(chatState));
        parameters.put(ParamField.POSITION, toPosition(chatParams.getPosition()));
        parameters.put(ParamField.CHUNK_ID, chatParams.getChunkId());
        parameters.put(ParamField.CHAT_PARAMS, chatParams);
        parameters.put(ParamField.CHAT_STATE, chatState);
        return parameters;
    }

    /**
     * 前端回传的暂停位置转成引擎位置链。
     *
     * <p>{@code ContentPosition.children} 是 {@code ChildNode}，其 {@code runtimeNodeId}
     * 承载下一层的节点 id，与 {@code ChatMessageAdapter} 的反向映射对应。</p>
     */
    private static Position toPosition(ContentPosition position) {
        if (position == null) {
            return null;
        }
        return new Position(position.getId(), position.getIndex(), toPosition(position.getChildren()));
    }

    private static Position toPosition(ChildNode child) {
        if (child == null) {
            return null;
        }
        return new Position(child.getRuntimeNodeId(), null, toPosition(child.getChildNode()));
    }

    /**
     * 知识库工作流参数。
     */
    public static Map<String, Object> forKnowledge(KnowledgeParams knowledgeParams) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put(ParamField.ACTION_ID, knowledgeParams.getActionId());
        parameters.put(ParamField.KNOWLEDGE_ID, knowledgeParams.getKnowledgeId());
        parameters.put(ParamField.DATA_SOURCE, knowledgeParams.getDataSource());
        parameters.put(ParamField.DEBUG, knowledgeParams.isDebug());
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
            item.put(NodeField.QUESTION, record.getProblemText());
            item.put(NodeField.ANSWER, record.getAnswerText());
            item.put(ChatField.NODE_DETAILS, record.getDetails());
            records.add(item);
        }
        return records;
    }
}
