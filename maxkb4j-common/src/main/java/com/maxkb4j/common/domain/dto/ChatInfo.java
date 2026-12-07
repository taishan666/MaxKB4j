package com.maxkb4j.common.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class ChatInfo implements Serializable {

    private String chatId;
    private String appId;
    private String chatUserId;
    private List<ChatRecordDTO> chatRecordList = new CopyOnWriteArrayList<>();
    private Map<String, Object> chatVariables = new ConcurrentHashMap<>(10);


    public ChatInfo(String chatId, String appId) {
        this(chatId, appId, null);
    }

    public ChatInfo(String chatId, String appId, String chatUserId) {
        this.chatId = chatId;
        this.appId = appId;
        this.chatUserId = chatUserId;
    }

    public void putChatVariables(Map<String, Object> chatVariables) {
        this.chatVariables.putAll(chatVariables);
    }


    public synchronized void addChatRecord(ChatRecordDTO chatRecord) {
        String chatRecordId = chatRecord.getId();
        // 存在相同 id 的记录时替换，否则添加；id 为空的记录（外部注入的历史消息）没有可比身份，直接追加，
        // 否则与已有空 id 记录按相等匹配会误替换丢记录
        if (chatRecordId != null) {
            for (int i = 0; i < this.chatRecordList.size(); i++) {
                if (chatRecordId.equals(this.chatRecordList.get(i).getId())) {
                    this.chatRecordList.set(i, chatRecord);
                    return;
                }
            }
        }
        this.chatRecordList.add(chatRecord);
    }

}
