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


    public ChatMessageVO(String id,String chatId, String chatRecordId, String nodeId, String nodeName, String contentType,String content,String name,String arguments, ContentPosition position,String status) {
        this.chatId = chatId;
        this.chatRecordId = chatRecordId;
        MessageContent messageContent= MessageContent.builder()
                .id(id)
                .status(status)
                .type(contentType)
                .content(content)
                .name(name)
                .arguments(arguments)
                .nodeInfo(NodeInfo.builder()
                        .id(nodeId)
                        .name(nodeName)
                        .status(status)
                        .build())
                .position(ContentPosition.builder()
                        .id(nodeId)
                        .children(null)
                        .build())
                .chatId(chatId)
                .chatRecordId(chatRecordId)
                .build();
        this.content = List.of(messageContent);
    }


}
