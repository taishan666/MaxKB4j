package com.maxkb4j.workflow.service;

import com.alibaba.fastjson.JSON;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.common.domain.vo.MessageContent;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.message.FormContent;
import com.maxkb4j.workflow.message.NodeInfo;
import com.maxkb4j.workflow.message.TextContent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 内容块到聊天消息的适配回归：类型特有字段必须透传，不能只发通用字段。
 */
class ChatMessageAdapterTest {

    private static FormContent formContent() {
        return new FormContent(
                "chunk-1",
                List.of(Map.of("field", "name", "label", "姓名")),
                "请填写：{{form}}",
                true,
                NodeStatus.SUCCESS,
                new NodeInfo("form", "表单", NodeStatus.SUCCESS),
                new ContentPosition("form", 2, new ContentPosition("inner", null, null)),
                Map.of("name", "张三"));
    }

    @Test
    void 表单内容块的字段透传到消息对象() {
        ChatMessageVO message = ChatMessageAdapter.toMessage(formContent(), "chat-1", "rec-1");

        MessageContent segment = message.getContent().getFirst();
        assertThat(segment.getId()).isEqualTo("chunk-1");
        assertThat(segment.getType()).isEqualTo("FORM");
        assertThat(segment.getStatus()).isEqualTo("SUCCESS");
        assertThat(segment.getChatId()).isEqualTo("chat-1");
        assertThat(segment.getChatRecordId()).isEqualTo("rec-1");

        assertThat(segment.getFormFieldList())
                .as("字段列表必须送达，否则前端无法渲染表单")
                .hasSize(1);
        assertThat(segment.getFormFieldList().getFirst()).containsEntry("field", "name");
        assertThat(segment.getFormContentFormat()).isEqualTo("请填写：{{form}}");
        assertThat(segment.getIsSubmit()).isTrue();
        assertThat(segment.getFormData()).containsEntry("name", "张三");
    }

    @Test
    void 位置层级与迭代下标保留() {
        MessageContent segment = ChatMessageAdapter.toMessage(formContent(), "chat-1", "rec-1")
                .getContent().getFirst();

        assertThat(segment.getPosition().getId()).isEqualTo("form");
        assertThat(segment.getPosition().getIndex()).isEqualTo(2);
        assertThat(segment.getPosition().getChildren().getId()).isEqualTo("inner");
    }

    @Test
    void 表单字段按蛇形命名序列化() {
        String json = JSON.toJSONString(ChatMessageAdapter.toMessage(formContent(), "chat-1", "rec-1"));

        assertThat(json).contains("\"formFieldList\"");
        assertThat(json).contains("\"formContentFormat\"");
        assertThat(json).contains("\"isSubmit\"");
        assertThat(json).contains("\"formData\"");
    }

    @Test
    void 非表单内容块不带表单字段() {
        TextContent content = new TextContent("msg-1", "你好", NodeStatus.SUCCESS,
                new NodeInfo("reply", "回复", NodeStatus.SUCCESS), ContentPosition.of("reply"));

        MessageContent segment = ChatMessageAdapter.toMessage(content, "chat-1", "rec-1")
                .getContent().getFirst();

        assertThat(segment.getType()).isEqualTo("TEXT");
        assertThat(segment.getContent()).isEqualTo("你好");
        assertThat(segment.getFormFieldList()).isNull();
        assertThat(segment.getFormContentFormat()).isNull();
        assertThat(segment.getIsSubmit()).isNull();
        assertThat(segment.getFormData()).isNull();
    }
}
