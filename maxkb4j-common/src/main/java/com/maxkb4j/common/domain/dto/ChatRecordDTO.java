package com.maxkb4j.common.domain.dto;

import com.alibaba.fastjson.JSONArray;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class ChatRecordDTO {
    private String id;
    private String chatId;
    private String problemText;
    private String answerText;
    private JSONArray details;
    private JSONArray answerTextList;
    private InputMessage question;
    private JSONArray messages;
    private Integer index;
    private Float runTime;
    private Integer messageTokens;
    private Integer answerTokens;
    private String voteStatus;
    private String voteReason;
    private String voteOtherContent;
    private List<String> improveParagraphIdList;
    private Date createTime;

}
