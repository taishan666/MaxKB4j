package com.maxkb4j.workflow.context;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Scope;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 历史消息解析，对应 Python 版 {@code history_message.get_history_message}。
 *
 * <p>历史对话由调用方放进执行参数 {@code history_chat_record}，每条记录形如
 * {@code {question, answer, node_details}}。两种模式：</p>
 * <ul>
 *   <li>{@code WORKFLOW}——取整轮问答；</li>
 *   <li>{@code NODE}——只取本节点在每轮里的问答，本节点该轮未运行时跳过。</li>
 * </ul>
 */
public final class HistoryResolver {

    /** 执行参数中历史对话的键。 */
    public static final String HISTORY_PARAM = ParamField.HISTORY_CHAT_RECORD;
    /** 只取本节点在每轮里的问答。 */
    private static final String DIALOGUE_TYPE_NODE = "NODE";
    /** 记录中问题文本的键。 */
    private static final String QUESTION = NodeField.QUESTION;
    /** 记录中回答文本的键。 */
    private static final String ANSWER = NodeField.ANSWER;
    /** 记录中节点详情的键。 */
    private static final String NODE_DETAILS = ChatField.NODE_DETAILS;

    private HistoryResolver() {
    }

    /**
     * 解析历史消息。
     *
     * @param dialogueNumber 取最近多少轮；小于等于 0 时不取历史
     * @param dialogueType   {@code NODE} 取本节点问答，其余取整轮问答
     * @param runtimeNodeId  节点模式下的运行时节点 id
     */
    public static List<ChatMessage> resolve(NodeScope scope, int dialogueNumber, String dialogueType,
                                            String runtimeNodeId) {
        if (dialogueNumber <= 0) {
            return List.of();
        }
        List<?> records = historyRecords(scope);
        if (records.isEmpty()) {
            return List.of();
        }

        List<ChatMessage> messages = new ArrayList<>();
        int from = Math.max(records.size() - dialogueNumber, 0);
        for (int i = from; i < records.size(); i++) {
            if (!(records.get(i) instanceof Map<?, ?> record)) {
                continue;
            }
            if (DIALOGUE_TYPE_NODE.equals(dialogueType)) {
                appendNodeTurn(record, runtimeNodeId, messages);
            } else {
                appendWorkflowTurn(record, messages);
            }
        }
        return messages;
    }

    private static List<?> historyRecords(NodeScope scope) {
        Object value = scope.parameter(HISTORY_PARAM);
        return value instanceof List<?> list ? list : List.of();
    }

    private static void appendWorkflowTurn(Map<?, ?> record, List<ChatMessage> messages) {
        appendTurn(text(record.get(QUESTION)), text(record.get(ANSWER)), messages);
    }

    @SuppressWarnings("unchecked")
    private static void appendNodeTurn(Map<?, ?> record, String runtimeNodeId, List<ChatMessage> messages) {
        Object details = record.get(NODE_DETAILS);
        if (!(details instanceof Map<?, ?> detailsMap) || runtimeNodeId == null) {
            return;
        }
        Object nodeDetail = detailsMap.get(runtimeNodeId);
        if (!(nodeDetail instanceof Map<?, ?> nodeDetailMap)) {
            return;
        }
        appendTurn(text(nodeDetailMap.get(QUESTION)), text(nodeDetailMap.get(ANSWER)), messages);
    }

    private static void appendTurn(String question, String answer, List<ChatMessage> messages) {
        if (question != null && !question.isEmpty()) {
            messages.add(UserMessage.from(question));
        }
        if (answer != null && !answer.isEmpty()) {
            messages.add(AiMessage.from(answer));
        }
    }

    private static String text(Object value) {
        return value == null ? null : value.toString();
    }
}
