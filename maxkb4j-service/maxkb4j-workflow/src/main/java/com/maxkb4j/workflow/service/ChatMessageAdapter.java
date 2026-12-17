package com.maxkb4j.workflow.service;

import com.maxkb4j.common.domain.vo.*;
import com.maxkb4j.workflow.enums.NodeStatus;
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
        Map<String, Object> fields = content.toMap();
        com.maxkb4j.workflow.message.NodeInfo info = content.nodeInfo();
        Position position = content.position();
        String nodeId = position != null ? position.id() : (info == null ? null : info.id());
        String status = status(content.status());

        MessageContent segment = MessageContent.builder()
                .id(content.id())
                .type(content.type().name())
                .status(status)
                .content(string(fields, "content"))
                .name(string(fields, "name"))
                .arguments(string(fields, "arguments"))
                .chatId(chatId)
                .chatRecordId(chatRecordId)
                .nodeInfo(info == null ? null : NodeInfo.builder()
                        .id(info.id())
                        .name(info.name())
                        .status(status)
                        .build())
                .position(ContentPosition.builder()
                        .id(nodeId)
                        .index(position == null ? null : position.index())
                        .children(toChildNode(position == null ? null : position.children()))
                        .build())
                .formFieldList(mapList(fields.get("form_field_list")))
                .formContentFormat(string(fields, "form_content_format"))
                .isSubmit(bool(fields.get("is_submit")))
                .formData(map(fields.get("form_data")))
                .build();

        ChatMessageVO message = new ChatMessageVO();
        message.setChatId(chatId);
        message.setChatRecordId(chatRecordId);
        message.setContent(List.of(segment));
        return message;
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

    @SuppressWarnings("unchecked")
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

    private static String status(NodeStatus status) {
        if (status == null) {
            return "RUNNING";
        }
        return switch (status) {
            case SUCCESS -> "SUCCESS";
            case ERROR -> "FAILURE";
            case CANCELLED -> "CANCELLED";
            default -> "RUNNING";
        };
    }
}
