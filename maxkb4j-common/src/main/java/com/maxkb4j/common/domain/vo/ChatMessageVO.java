package com.maxkb4j.common.domain.vo;

import lombok.Data;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Data
@RequiredArgsConstructor
public class ChatMessageVO {
    private String chatId;
    private String chatRecordId;
    private List<MessageContent> content;


    public ChatMessageVO(String id,String chatId, String chatRecordId, String nodeId, String nodeName, String contentType,String content, ChildNode childNode,String status) {
        this.chatId = chatId;
        this.chatRecordId = chatRecordId;
        MessageContent messageContent= MessageContent.builder()
                .id(id)
                .status(status)
                .type(contentType)
                .content(content)
                .nodeInfo(NodeInfo.builder()
                        .id(nodeId)
                        .name(nodeName)
                        .status(status)
                        .build())
                .position(ContentPosition.builder()
                        .id(nodeId)
                        .build())
                .chatId(chatId)
                .chatRecordId(chatRecordId)
                .build();
        this.content = List.of(messageContent);
    }


}
