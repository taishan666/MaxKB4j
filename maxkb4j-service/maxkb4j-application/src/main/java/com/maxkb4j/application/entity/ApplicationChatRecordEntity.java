package com.maxkb4j.application.entity;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.application.typehandler.InputMessageTypeHandler;
import com.maxkb4j.common.typehandler.JSONBTypeHandler;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * @author tarzan
 * @date 2025-01-10 11:46:06
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "application_chat_record", autoResultMap = true)
public class ApplicationChatRecordEntity extends BaseEntity {
    private String voteStatus;
    private String voteReason;
    private String voteOtherContent;
    private String problemText;
    private String answerText;
    private Integer messageTokens;
    private Integer answerTokens;
    private Integer cost;
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject details;
    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> improveParagraphIdList;
    private Float runTime;
    private Integer index;
    private String chatId;
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONArray answerTextList;
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONArray messages;
    @TableField(typeHandler = InputMessageTypeHandler.class)
    private InputMessage question;
    /**
     * 工作流变量上下文快照：表单暂停时写入，续跑时读回交给引擎恢复。
     */
    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject workflowContext;

}
