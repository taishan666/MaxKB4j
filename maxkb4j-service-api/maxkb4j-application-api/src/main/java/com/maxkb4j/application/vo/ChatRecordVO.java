package com.maxkb4j.application.vo;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.InputMessage;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class ChatRecordVO {
    private String id;
    private String voteStatus;
    private String voteReason;
    private String voteOtherContent;
    private String problemText;
    private String answerText;
    private Integer messageTokens;
    private Integer answerTokens;
    private Integer cost;
    private List<String> improveParagraphIdList;
    private Float runTime;
    private Integer index;
    private String chatId;
    private JSONArray answerTextList;
    private InputMessage question;
    private JSONArray messages;
    private List<ParagraphRecordVO> paragraphList;
    private String paddingProblemText;
    private List<JSONObject> executionDetails;
    private Date createTime;
}
