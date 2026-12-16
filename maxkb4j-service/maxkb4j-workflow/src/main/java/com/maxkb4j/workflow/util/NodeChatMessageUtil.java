package com.maxkb4j.workflow.util;

import com.maxkb4j.common.constant.ContentType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ChildNode;
import com.maxkb4j.common.util.MessageConverter;
import com.maxkb4j.workflow.node.AbsNode;

public class NodeChatMessageUtil {

    /**
     * 判定消息是否为交互中断信号：表单（FORM）或用户选择（USER_SELECT）节点
     * 且已携带有效内容时，需要中断执行等待用户输入。
     *
     * @param message 待判定的消息
     * @return 是否需要中断
     */
    public static boolean isInterruptMessage(ChatMessageVO message) {
    /*    String nodeType = message.getNodeType();
        if (FORM.getKey().equals(nodeType) || USER_SELECT.getKey().equals(nodeType)) {
            return StringUtils.isNotBlank(message.getContent());
        }*/
        return false;
    }


    /**
     * 以当前节点身份统一构造聊天消息 VO（两个发送路径的公共构建逻辑）。
     */
    public static ChatMessageVO buildToolMessage(ChatParams chatParams,String id, String name,String arguments,String content, AbsNode node, String status) {
        return new ChatMessageVO(
                id,
                chatParams.getChatId(),
                chatParams.getChatRecordId(),
                node.getId(),
                node.getNodeName(),
                ContentType.TOOL,
                content,
                name,
                arguments,
                null,
                status);
    }

    /**
     * 以当前节点身份统一构造聊天消息 VO（两个发送路径的公共构建逻辑）。
     */
    public static ChatMessageVO buildChatMessage(ChatParams chatParams,String id, String contentType, String content, AbsNode node, ChildNode childNode, String status) {
        return MessageConverter.toChatMessageVO(
                id,
                chatParams.getChatId(),
                chatParams.getChatRecordId(),
                node.getId(),
                node.getNodeName(),
                contentType,
                content,
                childNode,
                status);
    }
}
