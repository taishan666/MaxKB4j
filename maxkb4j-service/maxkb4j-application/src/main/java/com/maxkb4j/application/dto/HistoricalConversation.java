package com.maxkb4j.application.dto;

import lombok.Data;

import java.util.Date;

@Data
public class HistoricalConversation {
    private String id;
    private String summary;
    private String applicationId;
    private Date createTime;
}
