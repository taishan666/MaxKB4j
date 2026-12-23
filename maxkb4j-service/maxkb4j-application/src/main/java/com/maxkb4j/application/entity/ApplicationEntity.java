package com.maxkb4j.application.entity;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.application.dto.LlmModelSetting;
import com.maxkb4j.application.typehandler.DatasetSettingTypeHandler;
import com.maxkb4j.common.typehandler.JSONBTypeHandler;
import com.maxkb4j.application.typehandler.LlmModelSettingTypeHandler;
import com.maxkb4j.common.typehandler.StringListTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;
import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 13:09:53
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName(value = "application", autoResultMap = true)
public class ApplicationEntity extends BaseEntity {

    private String name;

    private String desc;

    private String prologue;

    private Integer dialogueNumber;

    @TableField(typeHandler = DatasetSettingTypeHandler.class)
    private KnowledgeSetting knowledgeSetting;

    @TableField(typeHandler = LlmModelSettingTypeHandler.class)
    private LlmModelSetting modelSetting;

    private Boolean problemOptimization;

    private String modelId;

    private String userId;

    private String icon;

    private String type;

    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject workFlow;

    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject modelParamsSetting;

    private String sttModelId;

    private Boolean sttModelEnable;

    private Boolean sttAutoSend;

    private String ttsModelId;

    private Boolean ttsModelEnable;

    private Boolean ttsAutoplay;

    private String ttsType;

    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject ttsModelParamsSetting;

    private Boolean isPublish;

    private Date publishTime;

    /**
     * 是否上架到门户（门户仅展示 is_publish 且 is_portal 的应用）
     */
    private Boolean isPortal;

    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject defaultModelSetting;

    private String problemOptimizationPrompt;

    /*单位天*/
    private Integer cleanTime;

    private Boolean fileUploadEnable;

    @TableField(typeHandler = JSONBTypeHandler.class)
    private JSONObject fileUploadSetting;

    private String folderId;

    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> toolIds;

    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> applicationIds;

    @TableField(typeHandler = StringListTypeHandler.class)
    private List<String> knowledgeIds;

    private Boolean toolOutputEnable;

    private Boolean longTermEnable;


}
