package com.maxkb4j.workflow.service;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import com.maxkb4j.common.domain.vo.*;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.message.Position;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内容块到聊天消息的适配：引擎内部只认 {@link Content}，
 * 应用层只认 {@link ChatMessageVO}，转换收敛在这里。
 *
 * <p>内容块自身的字段除通用的 {@code content} / {@code name} / {@code arguments} 外，
 * 还有按类型才出现的字段（如表单的字段列表与提交状态），这里逐项透传，
 * 不能只取通用字段——否则前端拿不到表单数据。</p>
 */
public final class ChatMessageAdapter {

    private ChatMessageAdapter() {
    }

    public static ChatMessageVO toMessage(Content content, String chatId, String chatRecordId) {
        ChatMessageVO message = new ChatMessageVO();
        message.setChatId(chatId);
        message.setChatRecordId(chatRecordId);
        message.setContent(List.of(toContent(content)));
        return message;
    }

    /**
     * 内容块转消息内容块，供汇总输出与实时推送共用同一套字段映射。
     */
    public static MessageContent toContent(Content content) {
        Map<String, Object> fields = content.toMap();
        com.maxkb4j.workflow.message.NodeInfo info = content.nodeInfo();
        Position position = content.position();
        String nodeId = position != null ? position.id() : (info == null ? null : info.id());
        return MessageContent.builder()
                .id(content.id())
                .type(content.type().name())
                .status(content.status().name())
                .content(string(fields, NodeField.CONTENT))
                .name(string(fields, CommonField.NAME))
                .arguments(string(fields, CommonField.ARGUMENTS))
                .nodeInfo(info == null ? null : NodeInfo.builder()
                        .id(info.id())
                        .name(info.name())
                        .status(content.status().name())
                        .build())
                .position(ContentPosition.builder()
                        .id(nodeId)
                        .index(position == null ? null : position.index())
                        .children(toChildNode(position == null ? null : position.children()))
                        .build())
                .formFieldList(mapList(fields.get(FormField.FORM_FIELD_LIST)))
                .formContentFormat(string(fields, FormField.FORM_CONTENT_FORMAT))
                .isSubmit(bool(fields.get(FormField.IS_SUBMIT)))
                .formData(map(fields.get(FormField.FORM_DATA)))
                .build();
    }

    /**
     * 嵌套位置逐层转成子节点引用，循环与子应用的层级由此保留。
     */
    private static ChildNode toChildNode(Position position) {
        if (position == null) {
            return null;
        }
        ChildNode child = new ChildNode(null, position.id());
        child.setChildNode(toChildNode(position.children()));
        return child;
    }

    private static String string(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        return value == null ? null : value.toString();
    }

    private static Boolean bool(Object value) {
        return value instanceof Boolean flag ? flag : null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return value instanceof Map<?, ?> source ? new LinkedHashMap<>((Map<String, Object>) source) : null;
    }

    private static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?> source)) {
            return null;
        }
        List<Map<String, Object>> result = new ArrayList<>(source.size());
        for (Object item : source) {
            Map<String, Object> element = map(item);
            if (element != null) {
                result.add(element);
            }
        }
        return result;
    }

}
