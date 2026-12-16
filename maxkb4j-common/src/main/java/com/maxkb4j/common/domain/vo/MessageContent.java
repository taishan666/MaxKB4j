package com.maxkb4j.common.domain.vo;

import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class MessageContent {
    private String id;
    private String type;
    private String status;
    private String content;
    private String name;
    private String arguments;
    private String chatId;
    private String chatRecordId;
    private NodeInfo nodeInfo;
    private ContentPosition position;

}
