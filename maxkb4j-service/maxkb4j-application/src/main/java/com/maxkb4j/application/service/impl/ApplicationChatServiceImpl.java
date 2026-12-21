package com.maxkb4j.application.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.entity.*;
import com.maxkb4j.application.enums.AppType;
import com.maxkb4j.application.enums.ShareLinkType;
import com.maxkb4j.application.excel.ChatRecordDetailExcel;
import com.maxkb4j.application.mapper.ApplicationChatMapper;
import com.maxkb4j.application.mapper.ApplicationChatShareLinkMapper;
import com.maxkb4j.application.service.*;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.application.vo.ChatRecordDetailVO;
import com.maxkb4j.application.vo.ChatRecordVO;
import com.maxkb4j.application.vo.ShareChatVO;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatRecordDTO;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.AccessNumLimitException;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.service.IChatUserApi;
import com.maxkb4j.workflow.service.IWorkflowRunRegistry;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * @author tarzan
 * @date 2024-12-26 09:50:23
 */
@Service
@RequiredArgsConstructor
public class ApplicationChatServiceImpl extends ServiceImpl<ApplicationChatMapper, ApplicationChatEntity> implements IApplicationChatService {

    private final IApplicationChatRecordService chatRecordService;
    private final IApplicationService applicationService;
    private final ApplicationChatUserStatsService chatUserStatsService;
    private final IApplicationAccessTokenService accessTokenService;
    private final ApplicationVersionService applicationVersionService;
    private final TaskExecutor chatTaskExecutor;
    private final ApplicationChatShareLinkMapper chatShareLinkMapper;
    private final ChatHistory chatHistory;
    private final IChatService chatService;
    private final UserContext userContext;
    private final IChatUserApi chatUserApi;
    private final ClientIpResolver clientIpResolver;
    private final IWorkflowRunRegistry workflowRunRegistry;


    public IPage<ApplicationChatEntity> chatLogs(String appId, int page, int size, ChatQueryDTO query) {
        return baseMapper.chatLogs(new Page<>(page, size), appId, query);
    }

    @Override
    public IPage<HistoricalConversation> historicalConversation(String appId, String userId, int current, int size) {
        Page<ApplicationChatEntity> page = new Page<>(current, size);
        LambdaQueryWrapper<ApplicationChatEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApplicationChatEntity::getApplicationId, appId)
                .eq(ApplicationChatEntity::getChatUserId, userId)
                .eq(ApplicationChatEntity::getIsDeleted, false)
                .orderByDesc(ApplicationChatEntity::getCreateTime);
        return BeanUtil.copyPage(this.page(page, wrapper), HistoricalConversation.class);
    }

    public String chatOpen(String appId, boolean debug, String chatUserId) {
        if (!debug) {
            long count = applicationVersionService.lambdaQuery().eq(ApplicationVersionEntity::getApplicationId, appId).count();
            if (count == 0) {
                throw new ApiException("application.not.published");
            }
        }
        ApplicationChatEntity chatEntity = new ApplicationChatEntity();
        chatEntity.setSummary("新建对话");
        chatEntity.setApplicationId(appId);
        chatEntity.setChatUserId(chatUserId);
        chatEntity.setChatUserType(ChatUserType.CHAT_USER.getKey());
        chatEntity.setAsker(new JSONObject());
        chatEntity.setMeta(new JSONObject());
        chatEntity.setStarNum(0);
        chatEntity.setTrampleNum(0);
        chatEntity.setChatRecordCount(0);
        chatEntity.setMarkSum(0);
        super.save(chatEntity);
        return chatEntity.getId();
    }

    public ChatResponse chatMessage(ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        ApplicationVO application = applicationService.getAppDetail(chatState.getAppId(), chatState.getDebug());
        return chatMessage(application,chatParams,chatState,callback);
    }

    public ChatResponse chatMessage(ApplicationVO application,ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        String chatId=chatParams.getChatId();
        List<ChatRecordDTO> historyChatRecordList = chatHistory.load(chatId);
        chatState.setChatHistory(historyChatRecordList);
        String chatRecordId=chatParams.getChatRecordId();
        if(StringUtils.isBlank(chatRecordId)){
            chatParams.setChatRecordId(IdWorker.get32UUID());
            defaultChatRecordSave(chatParams);
        }else if(chatRecordService.getById(chatRecordId)==null){
            // 记录 id 可能由调用方预先生成（如应用节点派生的子应用记录）：id 非空不代表记录已落库，
            // 缺失时补建，否则后续 updateById 与历史追加都会落空；已存在则保持原样，续跑上下文才不被覆盖
            defaultChatRecordSave(chatParams);
        }
        ApplicationChatEntity chatEntity = ensureChat(chatId,chatState,chatParams.getMessage().getContent());
        chatState.setChatVariable(chatEntity.getMeta());
        // 非流式对话 / MCP tools/call 等调用方不传 callback，归一化为空回调，避免链路中 NPE
        ResultCallback<ChatMessageVO> safeCallback = callback != null ? callback : ResultCallback.noop();
        ChatResponse chatResponse = chatService.chatWorkFLow(getWorkFlow(application), chatParams, chatState, safeCallback);
        updateChat(chatId,chatResponse.getChatVariable());
        updateChatRecord(chatParams,chatResponse);
        chatHistory.append(chatId,chatRecordService.getById(chatParams.getChatRecordId()));
        safeCallback.onComplete();
        return chatResponse;
    }

    private JSONObject getWorkFlow(ApplicationVO application){
        if (AppType.WORK_FLOW.name().equals(application.getType())) {
           return application.getWorkFlow();
        }
        return buildWorkflow(application);
    }

    // ==================== 简单应用转工作流 ====================

    /** 模板节点 id：与 {@link #SIMPLE_WORKFLOW_TEMPLATE} 中的节点一一对应。 */
    private static final String BASE_NODE_ID = "base-node";
    private static final String START_NODE_ID = "start-node";
    private static final String SEARCH_KNOWLEDGE_NODE_ID = "fd0324fc-f5e4-4fa6-a2d9-cb251b467605";
    private static final String AI_CHAT_NODE_ID = "f7c3b4a2-cb80-4e47-b050-7fef0315daaf";
    private static final String DESIGNATED_REPLY_NODE_ID = "04dd6c1e-95f9-4757-bb3e-134d503fce54";
    private static final String QUESTION_NODE_ID = "a0089772-3821-474f-bb4f-9bfe32c1d95f";
    private static final String NO_REFERENCE_AI_CHAT_NODE_ID = "dd02a0d8-0ea1-41c4-8b64-0cb7d8963fd9";

    /** 提示词中引用开始节点问题、知识库检索结果的模板变量。 */
    private static final String QUESTION_REFERENCE = "{{开始.question}}";
    private static final String DATA_REFERENCE = "{{知识库检索.data}}";
    private static final String MEMORY_REFERENCE = "{{开始.memory}}";

    /**
     * 简单应用（SIMPLE）运行时使用的工作流模板：开始 → 问题优化判断 → 知识库检索 →
     * 命中判断（直接回复 / AI 对话 / 未命中分支）。
     *
     * <p>每次对话都重新解析一份，避免请求之间串配置。</p>
     */
    private static final String SIMPLE_WORKFLOW_TEMPLATE = """
            {
              "nodes": [
                {
                  "id": "base-node",
                  "type": "base-node",
                  "x": 120,
                  "y": 47,
                  "properties": {
                    "width": 600,
                    "height": 838,
                    "showNode": true,
                    "nodeName": "基本信息",
                    "config": {},
                    "enableException": false,
                    "inputFieldList": [],
                    "userInputConfig": {"title": "用户输入"},
                    "apiInputFieldList": [],
                    "chatInputFieldList": [],
                    "userInputFieldList": [
                      {
                        "field": "problem_optimization",
                        "inputType": "SwitchInput",
                        "required": true,
                        "showDefaultValue": true,
                        "defaultValue": false
                      },
                      {
                        "field": "ai_questioning",
                        "inputType": "SwitchInput",
                        "required": true,
                        "showDefaultValue": true,
                        "defaultValue": false
                      }
                    ],
                    "nodeData": {
                      "name": "",
                      "desc": "",
                      "prologue": "",
                      "ttsType": "BROWSER",
                      "sttAutoSend": false,
                      "sttModelId": "",
                      "ttsAutoplay": false,
                      "ttsModelId": "",
                      "longTermEnable": false,
                      "sttModelEnable": false,
                      "ttsModelEnable": false,
                      "sttModelIdType": "default",
                      "fileUploadEnable": false,
                      "longTermModelId": "",
                      "fileUploadSetting": {
                        "audio": false,
                        "image": false,
                        "other": false,
                        "video": false,
                        "document": true,
                        "maxFiles": 3,
                        "fileLimit": 50,
                        "urlUpload": false,
                        "localUpload": true,
                        "otherExtensions": ["PPT", "DOC"]
                      },
                      "longTermTriggerType": "ROUND",
                      "longTermModelIdType": "default",
                      "sttModelParamsSetting": {},
                      "ttsModelParamsSetting": {},
                      "longTermTriggerSetting": {"rounds": 10},
                      "longTermModelParamsSetting": {}
                    }
                  }
                },
                {
                  "id": "start-node",
                  "type": "start-node",
                  "x": 120,
                  "y": 1008,
                  "properties": {
                    "width": 320,
                    "height": 552,
                    "showNode": true,
                    "nodeName": "开始",
                    "enableException": false,
                    "fields": [{"label": "用户问题", "value": "question"}],
                    "globalFields": [{"label": "当前时间", "value": "time"}],
                    "config": {
                      "fields": [{"label": "用户问题", "value": "question"}],
                      "chatFields": [],
                      "globalFields": [
                        {"label": "当前时间", "value": "time"},
                        {"label": "历史聊天记录", "value": "historyContext"},
                        {"label": "对话 ID", "value": "chatId"},
                        {"label": "对话用户 ID", "value": "chatUserId"},
                        {"label": "对话用户类型", "value": "chatUserType"},
                        {"label": "对话用户组", "value": "chatUserGroup"},
                        {"label": "对话用户", "value": "chatUser"},
                        {"label": "问题优化", "value": "problem_optimization"},
                        {"label": "是否ai回复", "value": "ai_questioning"}
                      ]
                    }
                  }
                },
                {
                  "id": "fd0324fc-f5e4-4fa6-a2d9-cb251b467605",
                  "type": "search-knowledge-node",
                  "x": 2407,
                  "y": 1060,
                  "properties": {
                    "width": 320,
                    "height": 816,
                    "showNode": true,
                    "nodeName": "知识库检索",
                    "condition": "AND",
                    "enableException": false,
                    "config": {
                      "fields": [
                        {"label": "检索结果的分段列表", "value": "paragraphList"},
                        {"label": "满足直接回答的分段列表", "value": "isHitHandlingMethodList"},
                        {"label": "检索结果", "value": "data"},
                        {"label": "满足直接回答的分段内容", "value": "directlyReturn"}
                      ]
                    },
                    "nodeData": {
                      "knowledgeIds": [],
                      "knowledgeList": [],
                      "showKnowledge": true,
                      "knowledgeSetting": {
                        "topN": 3,
                        "similarity": 0.6,
                        "searchMode": "embedding",
                        "maxParagraphCharNumber": 5000
                      },
                      "searchScopeType": "custom",
                      "searchScopeSource": "knowledge",
                      "allKnowledgeIdList": [],
                      "searchScopeReference": [],
                      "questionReferenceAddress": ["124fe8a0-70fa-42cb-b854-4b6c02ebb836", "Group1"],
                      "noPermissionKnowledgeIdList": [],
                      "imageList": []
                    }
                  }
                },
                {
                  "id": "420a6e4f-44ff-4847-bb81-0923630846b5",
                  "type": "condition-node",
                  "x": 3050,
                  "y": 1029,
                  "properties": {
                    "width": 600,
                    "height": 502,
                    "showNode": true,
                    "nodeName": "判断器",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "分支名称", "value": "branchName"}]},
                    "nodeData": {
                      "branch": [
                        {
                          "id": "7887",
                          "type": "IF",
                          "condition": "and",
                          "conditions": [
                            {
                              "field": ["fd0324fc-f5e4-4fa6-a2d9-cb251b467605", "isHitHandlingMethodList"],
                              "value": "1",
                              "compare": "is_not_null"
                            }
                          ]
                        },
                        {
                          "id": "6847",
                          "type": "ELSE IF 1",
                          "condition": "and",
                          "conditions": [
                            {
                              "field": ["fd0324fc-f5e4-4fa6-a2d9-cb251b467605", "paragraphList"],
                              "value": "1",
                              "compare": "is_not_null"
                            }
                          ]
                        },
                        {"id": "2794", "type": "ELSE", "condition": "and", "conditions": []}
                      ]
                    },
                    "branchConditionList": [
                      {"id": "7887", "index": 0, "height": 118},
                      {"id": "6847", "index": 1, "height": 118},
                      {"id": "2794", "index": 2, "height": 48}
                    ]
                  }
                },
                {
                  "id": "36a440a9-5b00-4d82-b13a-8e7819112918",
                  "type": "reply-node",
                  "x": 3770,
                  "y": 140,
                  "properties": {
                    "width": 320,
                    "height": 377,
                    "showNode": true,
                    "nodeName": "指定回复",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "内容", "value": "answer"}]},
                    "nodeData": {
                      "fields": ["fd0324fc-f5e4-4fa6-a2d9-cb251b467605", "directlyReturn"],
                      "content": "",
                      "isResult": true,
                      "replyType": "referencing",
                      "contentType": "TEXT"
                    }
                  }
                },
                {
                  "id": "f7c3b4a2-cb80-4e47-b050-7fef0315daaf",
                  "type": "ai-chat-node",
                  "x": 3770,
                  "y": 1018,
                  "properties": {
                    "width": 320,
                    "height": 1105,
                    "showNode": true,
                    "nodeName": "AI 对话",
                    "condition": "AND",
                    "enableException": false,
                    "config": {
                      "fields": [
                        {"label": "AI 回答内容", "value": "answer"},
                        {"label": "思考过程", "value": "reasoningContent"},
                        {"label": "历史聊天记录", "value": "historyMessage"}
                      ]
                    },
                    "nodeData": {
                      "prompt": "",
                      "system": "",
                      "modelId": "",
                      "modelIdType": "custom",
                      "modelIdReference": [],
                      "toolIds": [],
                      "applicationIds": [],
                      "imageList": [],
                      "isResult": true,
                      "dialogueType": "WORKFLOW",
                      "dialogueNumber": 1,
                      "toolOutputEnable": true,
                      "modelSetting": {
                        "reasoningContentEnable": false,
                        "reasoningContent_start": "<think>",
                        "reasoningContent_end": "</think>"
                      },
                      "modelParamsSetting": {}
                    }
                  }
                },
                {
                  "id": "04dd6c1e-95f9-4757-bb3e-134d503fce54",
                  "type": "reply-node",
                  "x": 4360,
                  "y": 1955,
                  "properties": {
                    "width": 320,
                    "height": 475,
                    "showNode": true,
                    "nodeName": "指定回复1",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "内容", "value": "answer"}]},
                    "nodeData": {
                      "fields": [],
                      "content": "抱歉，没有在知识库查询到相关内容，请提供更详细的信息。",
                      "isResult": true,
                      "replyType": "content",
                      "contentType": "TEXT"
                    }
                  }
                },
                {
                  "id": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94",
                  "type": "condition-node",
                  "x": 840,
                  "y": 1030,
                  "properties": {
                    "width": 600,
                    "height": 376,
                    "showNode": true,
                    "nodeName": "判断器1",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "分支名称", "value": "branchName"}]},
                    "nodeData": {
                      "branch": [
                        {
                          "id": "gWldyeZ3CMPKS9teLWQeI",
                          "type": "IF",
                          "condition": "and",
                          "conditions": [
                            {"field": ["global", "problem_optimization"], "value": "1", "compare": "is_true"}
                          ]
                        },
                        {"id": "TvdY3NQkSdYbC8A15VrId", "type": "ELSE", "condition": "and", "conditions": []}
                      ]
                    },
                    "branchConditionList": [
                      {"id": "gWldyeZ3CMPKS9teLWQeI", "index": 0, "height": 118},
                      {"id": "TvdY3NQkSdYbC8A15VrId", "index": 1, "height": 48}
                    ]
                  }
                },
                {
                  "id": "a0089772-3821-474f-bb4f-9bfe32c1d95f",
                  "type": "question-node",
                  "x": 1405,
                  "y": 482,
                  "properties": {
                    "width": 320,
                    "height": 761,
                    "showNode": true,
                    "nodeName": "问题优化",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "问题优化结果", "value": "answer"}]},
                    "nodeData": {
                      "prompt": "{{开始.question}}",
                      "system": "# 角色\\n你是一位问题优化大师，擅长根据上下文精准揣测用户意图，并对用户提出的问题进行优化。\\n## 技能\\n### 技能 1: 优化问题\\n2. 接收用户输入的问题。\\n3. 依据上下文仔细分析问题含义。\\n4. 输出优化后的问题。\\n\\n## 限制:\\n- 仅返回优化后的问题，不进行额外解释或说明。\\n- 确保优化后的问题准确反映原始问题意图，不得改变原意。",
                      "modelId": "",
                      "modelIdType": "default",
                      "modelIdReference": [],
                      "isResult": false,
                      "dialogueType": "NODE",
                      "dialogueNumber": 0,
                      "modelParamsSetting": {}
                    }
                  }
                },
                {
                  "id": "124fe8a0-70fa-42cb-b854-4b6c02ebb836",
                  "type": "variable-aggregation-node",
                  "x": 1937,
                  "y": 1073,
                  "properties": {
                    "width": 455,
                    "height": 492,
                    "showNode": true,
                    "nodeName": "变量聚合",
                    "condition": "OR",
                    "enableException": false,
                    "config": {"fields": [{"label": "Group1", "value": "Group1"}]},
                    "nodeData": {
                      "strategy": "first_non_null",
                      "isResult": true,
                      "groupList": [
                        {
                          "id": "A5aBuBrQJ5hq12mKSJNiQ",
                          "field": "Group1",
                          "label": "Group1",
                          "variableList": [
                            {
                              "v_id": "0bmeMSbo9696jwbfp3jDX",
                              "variable": ["a0089772-3821-474f-bb4f-9bfe32c1d95f", "answer"]
                            },
                            {
                              "v_id": "1YHRj-fr3_IQpELv_HAdC",
                              "variable": ["start-node", "question"]
                            }
                          ]
                        }
                      ]
                    }
                  }
                },
                {
                  "id": "dd02a0d8-0ea1-41c4-8b64-0cb7d8963fd9",
                  "type": "ai-chat-node",
                  "x": 4360,
                  "y": 958,
                  "properties": {
                    "width": 320,
                    "height": 1105,
                    "showNode": true,
                    "nodeName": "AI 对话1",
                    "condition": "AND",
                    "enableException": false,
                    "config": {
                      "fields": [
                        {"label": "AI 回答内容", "value": "answer"},
                        {"label": "思考过程", "value": "reasoningContent"},
                        {"label": "历史聊天记录", "value": "historyMessage"}
                      ]
                    },
                    "nodeData": {
                      "prompt": "{{开始.question}}",
                      "system": "",
                      "modelId": "",
                      "modelIdType": "custom",
                      "modelIdReference": [],
                      "toolIds": [],
                      "applicationIds": [],
                      "imageList": [],
                      "isResult": true,
                      "dialogueType": "WORKFLOW",
                      "dialogueNumber": 0,
                      "toolOutputEnable": true,
                      "modelSetting": {
                        "reasoningContentEnable": false,
                        "reasoningContent_start": "<think>",
                        "reasoningContent_end": "</think>"
                      },
                      "modelParamsSetting": {}
                    }
                  }
                },
                {
                  "id": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4",
                  "type": "condition-node",
                  "x": 3770,
                  "y": 1950,
                  "properties": {
                    "width": 600,
                    "height": 376,
                    "showNode": true,
                    "nodeName": "判断器2",
                    "condition": "AND",
                    "enableException": false,
                    "config": {"fields": [{"label": "分支名称", "value": "branchName"}]},
                    "nodeData": {
                      "branch": [
                        {
                          "id": "Iu8b0BMQU9xXWy5JbcTnz",
                          "type": "IF",
                          "condition": "and",
                          "conditions": [
                            {"field": ["global", "ai_questioning"], "value": "1", "compare": "is_true"}
                          ]
                        },
                        {"id": "s-groW06vt6a7B-aqDqnX", "type": "ELSE", "condition": "and", "conditions": []}
                      ]
                    },
                    "branchConditionList": [
                      {"id": "Iu8b0BMQU9xXWy5JbcTnz", "index": 0, "height": 118},
                      {"id": "s-groW06vt6a7B-aqDqnX", "index": 1, "height": 48}
                    ]
                  }
                }
              ],
              "edges": [
                {
                  "id": "e4b4bb4e-35ed-40a4-b4e7-b86f77131d92",
                  "type": "app-edge",
                  "sourceNodeId": "start-node",
                  "targetNodeId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94",
                  "sourceAnchorId": "start-node_right",
                  "targetAnchorId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94_left",
                  "properties": {}
                },
                {
                  "id": "0ea723ab-bebd-4058-98af-74b6c5f03260",
                  "type": "app-edge",
                  "sourceNodeId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94",
                  "targetNodeId": "a0089772-3821-474f-bb4f-9bfe32c1d95f",
                  "sourceAnchorId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94_gWldyeZ3CMPKS9teLWQeI_right",
                  "targetAnchorId": "a0089772-3821-474f-bb4f-9bfe32c1d95f_left",
                  "properties": {}
                },
                {
                  "id": "c0c675d3-cb0b-4b67-8009-16951303791d",
                  "type": "app-edge",
                  "sourceNodeId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94",
                  "targetNodeId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836",
                  "sourceAnchorId": "b4dd9d45-25f0-4b01-9ec3-557a46a97d94_TvdY3NQkSdYbC8A15VrId_right",
                  "targetAnchorId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836_left",
                  "properties": {}
                },
                {
                  "id": "0c1d5fc1-6ab2-431e-afdc-9f332ce8b466",
                  "type": "app-edge",
                  "sourceNodeId": "a0089772-3821-474f-bb4f-9bfe32c1d95f",
                  "targetNodeId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836",
                  "sourceAnchorId": "a0089772-3821-474f-bb4f-9bfe32c1d95f_right",
                  "targetAnchorId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836_left",
                  "properties": {}
                },
                {
                  "id": "422564a4-2b0a-469b-be86-ded4204e7742",
                  "type": "app-edge",
                  "sourceNodeId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836",
                  "targetNodeId": "fd0324fc-f5e4-4fa6-a2d9-cb251b467605",
                  "sourceAnchorId": "124fe8a0-70fa-42cb-b854-4b6c02ebb836_right",
                  "targetAnchorId": "fd0324fc-f5e4-4fa6-a2d9-cb251b467605_left",
                  "properties": {}
                },
                {
                  "id": "6a8d23d9-5179-424e-80c2-f08d37cdb8d4",
                  "type": "app-edge",
                  "sourceNodeId": "fd0324fc-f5e4-4fa6-a2d9-cb251b467605",
                  "targetNodeId": "420a6e4f-44ff-4847-bb81-0923630846b5",
                  "sourceAnchorId": "fd0324fc-f5e4-4fa6-a2d9-cb251b467605_right",
                  "targetAnchorId": "420a6e4f-44ff-4847-bb81-0923630846b5_left",
                  "properties": {}
                },
                {
                  "id": "56006748-d9fe-491b-a14b-04fd568cac08",
                  "type": "app-edge",
                  "sourceNodeId": "420a6e4f-44ff-4847-bb81-0923630846b5",
                  "targetNodeId": "36a440a9-5b00-4d82-b13a-8e7819112918",
                  "sourceAnchorId": "420a6e4f-44ff-4847-bb81-0923630846b5_7887_right",
                  "targetAnchorId": "36a440a9-5b00-4d82-b13a-8e7819112918_left",
                  "properties": {}
                },
                {
                  "id": "9bc8721b-07aa-4730-9347-910ed64e26b9",
                  "type": "app-edge",
                  "sourceNodeId": "420a6e4f-44ff-4847-bb81-0923630846b5",
                  "targetNodeId": "f7c3b4a2-cb80-4e47-b050-7fef0315daaf",
                  "sourceAnchorId": "420a6e4f-44ff-4847-bb81-0923630846b5_6847_right",
                  "targetAnchorId": "f7c3b4a2-cb80-4e47-b050-7fef0315daaf_left",
                  "properties": {}
                },
                {
                  "id": "a0cee2ac-4d0d-4b68-8cb2-ca2cb39993e9",
                  "type": "app-edge",
                  "sourceNodeId": "420a6e4f-44ff-4847-bb81-0923630846b5",
                  "targetNodeId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4",
                  "sourceAnchorId": "420a6e4f-44ff-4847-bb81-0923630846b5_2794_right",
                  "targetAnchorId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4_left",
                  "properties": {}
                },
                {
                  "id": "cd66759a-bcb9-4d61-806b-7bde23ae4582",
                  "type": "app-edge",
                  "sourceNodeId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4",
                  "targetNodeId": "dd02a0d8-0ea1-41c4-8b64-0cb7d8963fd9",
                  "sourceAnchorId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4_Iu8b0BMQU9xXWy5JbcTnz_right",
                  "targetAnchorId": "dd02a0d8-0ea1-41c4-8b64-0cb7d8963fd9_left",
                  "properties": {}
                },
                {
                  "id": "7113c5b7-d9d6-4f49-a030-24eaeee00e7d",
                  "type": "app-edge",
                  "sourceNodeId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4",
                  "targetNodeId": "04dd6c1e-95f9-4757-bb3e-134d503fce54",
                  "sourceAnchorId": "f9ae6300-5b07-4244-9b88-2a5e7329e1d4_s-groW06vt6a7B-aqDqnX_right",
                  "targetAnchorId": "04dd6c1e-95f9-4757-bb3e-134d503fce54_left",
                  "properties": {}
                }
              ]
            }
            """;

    /**
     * 按应用配置填充简单应用工作流模板。
     *
     * <p>对应 Python 版 {@code chat/template/agent_simple.build_workflow}：
     * 把应用上的问题优化、知识库、模型、提示词、工具等配置写进模板的对应节点。</p>
     */
    private JSONObject buildWorkflow(ApplicationVO application){
        JSONObject workflow = JSON.parseObject(SIMPLE_WORKFLOW_TEMPLATE);

        KnowledgeSetting knowledgeSetting = application.getKnowledgeSetting();
        LlmModelSetting modelSetting = application.getModelSetting();
        // 未命中知识库时：开启兜底且配置了兜底回复走指定回复，否则走 AI 回复
        String fallbackResponse = knowledgeSetting == null ? null : knowledgeSetting.getFallbackResponse();
        boolean designatedAnswer = knowledgeSetting != null
                && Boolean.TRUE.equals(knowledgeSetting.getFallbackEnable())
                && StringUtils.isNotBlank(fallbackResponse);
        boolean aiQuestioning = !designatedAnswer;

        // 基本信息：用户输入字段默认值（问题优化、未命中知识库是否 AI 回复）
        JSONArray userInputFieldList = nodeProperties(workflow, BASE_NODE_ID).getJSONArray("userInputFieldList");
        userInputFieldList.getJSONObject(0).put("defaultValue", Boolean.TRUE.equals(application.getProblemOptimization()));
        userInputFieldList.getJSONObject(1).put("defaultValue", aiQuestioning);

        // 长期记忆：开始节点声明 memory 字段，提示词里用 {{开始.memory}} 引用
        String memoryReference = "";
        if (Boolean.TRUE.equals(application.getLongTermEnable())) {
            JSONObject startConfig = nodeProperties(workflow, START_NODE_ID).getJSONObject("config");
            startConfig.getJSONArray("fields").add(new JSONObject(Map.of("label", "长期记忆", "value", "memory")));
            memoryReference = MEMORY_REFERENCE;
        }
        String systemPrompt = StringUtils.defaultString(modelSetting == null ? null : modelSetting.getSystem())
                .replace("{memory}", memoryReference);

        String modelId = StringUtils.defaultString(application.getModelId());
        JSONObject modelParamsSetting = application.getModelParamsSetting() == null
                ? new JSONObject() : new JSONObject(application.getModelParamsSetting());
        List<String> toolIds = application.getToolIds() == null ? List.of() : application.getToolIds();
        List<String> applicationIds = application.getApplicationIds() == null ? List.of() : application.getApplicationIds();
        int dialogueNumber = application.getDialogueNumber() == null ? 0 : application.getDialogueNumber();
        boolean toolOutputEnable = Boolean.TRUE.equals(application.getToolOutputEnable());
        JSONObject aiModelSetting = buildAiModelSetting(modelSetting);

        // 问题优化
        JSONObject questionNodeData = nodeData(workflow, QUESTION_NODE_ID);
        questionNodeData.put("modelId", modelId);
        questionNodeData.put("prompt", StringUtils.defaultString(application.getProblemOptimizationPrompt())
                .replace("{question}", QUESTION_REFERENCE));
        questionNodeData.put("modelParamsSetting", modelParamsSetting);

        // 知识库检索
        JSONObject searchNodeData = nodeData(workflow, SEARCH_KNOWLEDGE_NODE_ID);
        searchNodeData.put("knowledgeIds", application.getKnowledgeIds() == null ? List.of() : application.getKnowledgeIds());
        searchNodeData.put("knowledgeSetting", knowledgeSetting == null
                ? new JSONObject() : (JSONObject) JSON.toJSON(knowledgeSetting));

        // 命中知识库的 AI 对话
        JSONObject aiChatNodeData = nodeData(workflow, AI_CHAT_NODE_ID);
        aiChatNodeData.put("modelSetting", aiModelSetting);
        aiChatNodeData.put("modelId", modelId);
        aiChatNodeData.put("modelParamsSetting", modelParamsSetting);
        aiChatNodeData.put("prompt", StringUtils.defaultString(modelSetting == null ? null : modelSetting.getPrompt())
                .replace("{question}", QUESTION_REFERENCE)
                .replace("{data}", DATA_REFERENCE));
        aiChatNodeData.put("system", systemPrompt);
        aiChatNodeData.put("toolIds", toolIds);
        aiChatNodeData.put("applicationIds", applicationIds);
        aiChatNodeData.put("dialogueNumber", dialogueNumber);
        aiChatNodeData.put("toolOutputEnable", toolOutputEnable);

        // 未命中知识库的 AI 对话
        JSONObject noReferenceAiChatNodeData = nodeData(workflow, NO_REFERENCE_AI_CHAT_NODE_ID);
        noReferenceAiChatNodeData.put("modelSetting", aiModelSetting);
        noReferenceAiChatNodeData.put("modelId", modelId);
        noReferenceAiChatNodeData.put("modelParamsSetting", modelParamsSetting);
        noReferenceAiChatNodeData.put("prompt",
                StringUtils.defaultString(modelSetting == null ? null : modelSetting.getNoReferencesPrompt())
                        .replace("{question}", QUESTION_REFERENCE));
        noReferenceAiChatNodeData.put("system", systemPrompt);
        noReferenceAiChatNodeData.put("toolIds", toolIds);
        noReferenceAiChatNodeData.put("applicationIds", applicationIds);
        noReferenceAiChatNodeData.put("dialogueNumber", dialogueNumber);
        noReferenceAiChatNodeData.put("toolOutputEnable", toolOutputEnable);

        // 未命中知识库的指定回复
        if (designatedAnswer) {
            nodeData(workflow, DESIGNATED_REPLY_NODE_ID)
                    .put("content", fallbackResponse.replace("{memory}", memoryReference));
        }

        return workflow;
    }

    /**
     * AI 对话节点的模型设置：推理内容开关取应用配置，起止标记使用默认值。
     */
    private static JSONObject buildAiModelSetting(LlmModelSetting modelSetting) {
        JSONObject aiModelSetting = new JSONObject();
        aiModelSetting.put("reasoningContentEnable",
                modelSetting != null && Boolean.TRUE.equals(modelSetting.getReasoningContentEnable()));
        aiModelSetting.put("reasoningContent_start", "<think>");
        aiModelSetting.put("reasoningContent_end", "</think>");
        return aiModelSetting;
    }

    private static JSONObject node(JSONObject workflow, String nodeId) {
        JSONArray nodes = workflow.getJSONArray("nodes");
        for (int i = 0; i < nodes.size(); i++) {
            JSONObject node = nodes.getJSONObject(i);
            if (node != null && nodeId.equals(node.getString("id"))) {
                return node;
            }
        }
        throw new IllegalStateException("工作流模板缺少节点: " + nodeId);
    }

    private static JSONObject nodeProperties(JSONObject workflow, String nodeId) {
        return node(workflow, nodeId).getJSONObject("properties");
    }

    private static JSONObject nodeData(JSONObject workflow, String nodeId) {
        return nodeProperties(workflow, nodeId).getJSONObject("nodeData");
    }

    private void defaultChatRecordSave(ChatParams chatParams) {
        ApplicationChatRecordEntity chatRecordEntity = new ApplicationChatRecordEntity();
        chatRecordEntity.setId(chatParams.getChatRecordId());
        chatRecordEntity.setChatId(chatParams.getChatId());
        chatRecordEntity.setProblemText("");
        chatRecordEntity.setAnswerTextList(new JSONArray());
        chatRecordEntity.setAnswerText("");
        chatRecordEntity.setQuestion(chatParams.getMessage());
        chatRecordEntity.setDetails(new JSONArray());
        chatRecordEntity.setWorkflowContext(new JSONObject());
        chatRecordEntity.setImproveParagraphIdList(List.of());
        chatRecordEntity.setMessageTokens(0);
        chatRecordEntity.setAnswerTokens(0);
        chatRecordEntity.setCost(0);
        chatRecordEntity.setIndex(0);
        chatRecordEntity.setRunTime(0f);
        chatRecordEntity.setVoteStatus("-1");
        chatRecordService.save(chatRecordEntity);
    }

    private ApplicationChatEntity ensureChat(String chatId, ChatState chatState, String question) {
        ApplicationChatEntity chat = super.getById(chatId);
        if (Objects.isNull(chat)) {
            chat=new ApplicationChatEntity();
            chat.setId(chatId);
            chat.setApplicationId(chatState.getAppId());
            chat.setChatUserId(chatState.getChatUserId());
            chat.setChatUserType(chatState.getChatUserType().name());
            chat.setAsker(chatState.getChatUser());
            chat.setMeta(new JSONObject());
            chat.setStarNum(0);
            chat.setTrampleNum(0);
            chat.setMarkSum(0);
            chat.setChatRecordCount(0);
            chat.setIpAddress(chatState.getIpAddress());
            chat.setSource(new JSONObject(Map.of("type", chatState.getSource())));
            String summary = StringUtils.substring(
                    StringUtils.defaultString(question),
                    0,
                    512
            );
            chat.setSummary(summary);
            chat.setIsDeleted(false);
            super.save(chat);
        }
        return chat;
    }

    private void updateChat(String chatId, JSONObject chatVariable) {
        long count=chatRecordService.lambdaQuery().eq(ApplicationChatRecordEntity::getChatId,chatId).count();
        ApplicationChatEntity chat = new ApplicationChatEntity();
        chat.setId(chatId);
        chat.setChatRecordCount((int) count);
        chat.setMeta(chatVariable);
        super.updateById(chat);
    }

    private void updateChatRecord(ChatParams chatParams, ChatResponse chatResponse) {
        String chatRecordId = chatParams.getChatRecordId();
        ApplicationChatRecordEntity chatRecordEntity = new ApplicationChatRecordEntity();
        chatRecordEntity.setId(chatRecordId);
        chatRecordEntity.setRunTime(chatResponse.getRunTime());
        chatRecordEntity.setMessageTokens(chatResponse.getMessageTokens());
        chatRecordEntity.setAnswerTokens(chatResponse.getAnswerTokens());
        chatRecordEntity.setDetails(chatResponse.getRunDetails());
        chatRecordEntity.setMessages(mergeMessages(chatParams, chatResponse.getMessages()));
        chatRecordEntity.setWorkflowContext(chatResponse.getWorkflowContext());
        chatRecordService.updateById(chatRecordEntity);
    }

    /**
     * 续跑时按 id 合并上一轮落库的 messages：本轮只产出暂停点之后的内容，暂停前已输出的块
     * （含未提交的表单）若被整体覆盖，刷新后表单会退回未提交态而可被重复提交。
     *
     * <p>新块按 id 覆盖旧块并保留原位置，其余旧块原样保留；非续跑轮次直接返回本轮结果。</p>
     */
    private JSONArray mergeMessages(ChatParams chatParams, JSONArray current) {
        if (chatParams.getPosition() == null || current == null) {
            return current;
        }
        JSONArray persisted = chatRecordService.getMessages(chatParams.getChatRecordId());
        if (persisted == null || persisted.isEmpty()) {
            return current;
        }
        Map<String, Object> merged = new LinkedHashMap<>();
        for (Object item : persisted) {
            putById(merged, item);
        }
        for (Object item : current) {
            putById(merged, item);
        }
        return new JSONArray(new ArrayList<>(merged.values()));
    }

    /**
     * 以块 id 为键登记内容块；缺 id 的块无法参与合并，退化为各自保留，避免互相覆盖。
     */
    private static void putById(Map<String, Object> merged, Object item) {
        if (!(item instanceof Map<?, ?> block)) {
            return;
        }
        Object id = block.get("id");
        merged.put(id == null ? UUID.randomUUID().toString() : String.valueOf(id), block);
    }


    /**
     * 异步执行对话，并负责统一收尾。
     * <p>
     * 错误出口唯一：业务抛出异常时由本方法的 whenComplete 统一走 callback.onError；
     * 业务正常返回时由业务侧自行调用 callback.onComplete，本方法不再重复收尾。
     * 约定：下层（pipeline/workflow）不得先向 callback 报错再抛异常，否则会重复收尾。
     * </p>
     */
    public CompletableFuture<Void> chatMessageAsync(ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        ResultCallback<ChatMessageVO> safeCallback = callback != null ? callback : ResultCallback.noop();
        CompletableFuture<Void> task = CompletableFuture
                .runAsync(() -> chatMessage(chatParams, chatState, safeCallback), chatTaskExecutor);
        task.whenComplete((ignored, throwable) -> {
            if (throwable == null) {
                return;
            }
            log.error("Async chatMessage failed", throwable);
            safeCallback.onError(throwable);
        });
        return task;
    }

    public CompletableFuture<Void> chatMessageAsync(ApplicationVO application,ChatParams chatParams, ChatState chatState, ResultCallback<ChatMessageVO> callback) {
        ResultCallback<ChatMessageVO> safeCallback = callback != null ? callback : ResultCallback.noop();
        CompletableFuture<Void> task = CompletableFuture
                .runAsync(() -> chatMessage(application,chatParams, chatState, safeCallback), chatTaskExecutor);
        task.whenComplete((ignored, throwable) -> {
            if (throwable == null) {
                return;
            }
            log.error("Async chatMessage failed", throwable);
            safeCallback.onError(throwable);
        });
        return task;
    }

    @Override
    public ChatState buildChatState(String appId, ChatParams chatParams,boolean debug) {
        String chatUserId = userContext.getUserId();
        return ChatState.builder()
                .appId(appId)
                .chatUserId(chatUserId)
                .chatUserType(ChatUserType.SYSTEM_USER)
                .chatUser(chatUserApi.resolveChatUser(ChatUserType.SYSTEM_USER, chatUserId, chatParams.getFormData()))
                .chatUserGroup(new JSONObject())
                .source(ChatSource.ONLINE)
                .ipAddress(clientIpResolver.getIp())
                .debug(debug)
                .build();
    }

    @Override
    public ApplicationVO checkChatAccess(ChatParams chatParams, ChatState chatState) {
        String chatId = chatParams.getChatId();
        ApplicationChatEntity chat = this.getById(chatId);
        if (chat != null && (!Objects.equals(chat.getApplicationId(), chatState.getAppId())
                || !Objects.equals(chat.getChatUserId(), chatState.getChatUserId()))) {
            throw new ApiException("chat.not.exists");
        }
        String chatRecordId = chatParams.getChatRecordId();
        if (StringUtils.isNotBlank(chatRecordId) && !chatRecordService.lambdaQuery()
                .eq(ApplicationChatRecordEntity::getId, chatRecordId)
                .eq(ApplicationChatRecordEntity::getChatId, chatId)
                .exists()) {
            throw new ApiException("chat.record.not.exists");
        }
        ApplicationVO application = applicationService.getAppDetail(chatState.getAppId(), chatState.getDebug());
        if (application == null) {
            throw new ApiException("application.not.exists");
        }
        return application;
    }

    /**
     * 判断当日访问次数是否已达上限。
     * <p>
     * 统计行通过数据库唯一索引 (chat_user_id, application_id) + ON CONFLICT DO NOTHING
     * 原子创建，计数通过 UPDATE ... +1 原子自增，避免并发下的重复行与丢失更新。
     * 统计行必须提前建好：后置处理 ChatPostHandler 会对其执行原子自增。
     * </p>
     */
    @Override
    public void checkChatLimit(ChatState chatState) {
        ChatUserType chatUserType = chatState.getChatUserType();
        String appId = chatState.getAppId();
        if (appId == null
                || (chatUserType != ChatUserType.ANONYMOUS_USER && chatUserType != ChatUserType.CHAT_USER)) {
            return;
        }
        String chatUserId = chatState.getChatUserId();
        boolean firstVisit = chatUserStatsService.ensureStatsExists(chatUserId, chatUserType, appId);
        // 首次访问计数必然为 0，直接放行，省去一次统计查询
        if (firstVisit) {
            return;
        }
        ApplicationAccessTokenEntity token = accessTokenService.accessToken(appId);
        Integer limit = token == null ? null : token.getAccessNum();
        // 未配置访问令牌或上限非正数时不限流
        if (limit == null || limit <= 0) {
            return;
        }
        int updated = chatUserStatsService.updateAccessNumIfLessThanLimit(chatUserId, appId,limit);
        if (updated==0) {
            throw new AccessNumLimitException();
        }
    }


    public void chatExport(String appId, List<String> ids, HttpServletResponse response) throws IOException {
        if (CollectionUtils.isNotEmpty(ids)) {
            writeChatExport(baseMapper.chatRecordDetail(appId, ids), response);
        }
    }

    void writeChatExport(List<ChatRecordDetailVO> list, HttpServletResponse response) throws IOException {
        List<ChatRecordDetailExcel> rows = BeanUtil.copyList(list, ChatRecordDetailExcel.class);
        EasyExcel.write(response.getOutputStream(), ChatRecordDetailExcel.class).sheet("sheet").doWrite(rows);
    }

    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteById(String chatId) {
        chatRecordService.lambdaUpdate().eq(ApplicationChatRecordEntity::getChatId, chatId).remove();
        return this.removeById(chatId);
    }

    @Override
    public boolean updateByApplicationId(String appId, String chatId, ApplicationChatEntity chatEntity) {
        if (belongsToApp(chatId, appId)) {
            ApplicationChatEntity entity = new ApplicationChatEntity();
            entity.setId(chatId);
            entity.setSummary(chatEntity.getSummary());
            entity.setMarkSum(chatEntity.getMarkSum());
            return this.updateById(entity);
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByApplicationId(String appId, String chatId) {
        if (belongsToApp(chatId, appId)) {
            // 先删关联的 chat_record，避免孤儿记录
            chatRecordService.lambdaUpdate().eq(ApplicationChatRecordEntity::getChatId, chatId).remove();
            return this.removeById(chatId);
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByChatIds(List<String> chatIds) {
        if (CollectionUtils.isEmpty(chatIds)) {
            return;
        }
        // 先删关联的 chat_record，再删会话，事务保证避免中途失败留下无记录的会话
        chatRecordService.lambdaUpdate().in(ApplicationChatRecordEntity::getChatId, chatIds).remove();
        this.remove(Wrappers.<ApplicationChatEntity>lambdaQuery().in(ApplicationChatEntity::getId, chatIds));
    }

    private boolean belongsToApp(String chatId, String appId) {
        return baseMapper.selectCount(Wrappers.<ApplicationChatEntity>lambdaQuery()
                .eq(ApplicationChatEntity::getId, chatId)
                .eq(ApplicationChatEntity::getApplicationId, appId)) > 0;
    }

    @Override
    public boolean isOwnedBy(String chatId, String appId, String userId) {
        return baseMapper.selectCount(Wrappers.<ApplicationChatEntity>lambdaQuery()
                .eq(ApplicationChatEntity::getId, chatId)
                .eq(ApplicationChatEntity::getApplicationId, appId)
                .eq(ApplicationChatEntity::getChatUserId, userId)) > 0;
    }

    @Override
    public Map<String, String> shareChat(String id, String chatId, ShareChatDTO dto) {
        if (!belongsToApp(chatId, id)) {
            throw new ApiException("common.record.not.exists");
        }
        List<String> chatRecordIds = dto.getChatRecordIds();
        if (!CollectionUtils.isEmpty(chatRecordIds)) {
            long expectedCount = chatRecordIds.stream().distinct().count();
            long actualCount = chatRecordService.lambdaQuery()
                    .eq(ApplicationChatRecordEntity::getChatId, chatId)
                    .in(ApplicationChatRecordEntity::getId, chatRecordIds)
                    .count();
            if (actualCount != expectedCount) {
                throw new ApiException("common.record.not.exists");
            }
        }
        ApplicationChatShareLinkEntity chatShareLink = new ApplicationChatShareLinkEntity();
        chatShareLink.setChatId(chatId);
        chatShareLink.setApplicationId(id);
        chatShareLink.setUserId(StpKit.USER.getLoginIdAsString());
        chatShareLink.setChatRecordIds(chatRecordIds);
        chatShareLink.setShareType(ShareLinkType.PUBLIC.name());
        chatShareLinkMapper.insert(chatShareLink);
        return Map.of("link", chatShareLink.getId());
    }

    @Override
    public IPage<ApplicationChatDTO> page(String appId, String userId, int current, int size) {
        Page<ApplicationChatEntity> page = new Page<>(current, size);
        LambdaQueryWrapper<ApplicationChatEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApplicationChatEntity::getApplicationId, appId).eq(ApplicationChatEntity::getChatUserId, userId);
        wrapper.orderByDesc(ApplicationChatEntity::getCreateTime);
        return BeanUtil.copyPage(this.page(page, wrapper), ApplicationChatDTO.class);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean clear(String appId, String userId) {
        // 先查出所有待删除的 chatId，避免孤儿记录
        List<String> chatIds = this.lambdaQuery()
                .select(ApplicationChatEntity::getId)
                .eq(ApplicationChatEntity::getApplicationId, appId)
                .eq(ApplicationChatEntity::getChatUserId, userId)
                .list()
                .stream()
                .map(ApplicationChatEntity::getId)
                .toList();
        if (!chatIds.isEmpty()) {
            chatRecordService.lambdaUpdate().in(ApplicationChatRecordEntity::getChatId, chatIds).remove();
        }
        LambdaQueryWrapper<ApplicationChatEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApplicationChatEntity::getApplicationId, appId).eq(ApplicationChatEntity::getChatUserId, userId);
        return this.remove(wrapper);
    }

    @Override
    public boolean updateDtoById(ApplicationChatDTO applicationChatDTO) {
        ApplicationChatEntity entity = new ApplicationChatEntity();
        entity.setId(applicationChatDTO.getId());
        entity.setSummary(applicationChatDTO.getSummary());
        entity.setStarNum(applicationChatDTO.getStarNum());
        entity.setTrampleNum(applicationChatDTO.getTrampleNum());
        entity.setMarkSum(applicationChatDTO.getMarkSum());
        return this.updateById(entity);
    }

    @Override
    public ShareChatVO shareChat(String id) {
        ShareChatVO shareChatVO = new ShareChatVO();
        ApplicationChatShareLinkEntity chatShareLink = chatShareLinkMapper.selectById(id);
        if (chatShareLink == null) {
            throw new ApiException("common.record.not.exists");
        }
        ApplicationChatEntity chatEntity = this.lambdaQuery().select(ApplicationChatEntity::getSummary).eq(ApplicationChatEntity::getId, chatShareLink.getChatId()).one();
        shareChatVO.setSummary(chatEntity != null ? chatEntity.getSummary() : null);
        List<ChatRecordVO> chatRecordList = chatRecordService.listVOByIds(chatShareLink.getChatId(), chatShareLink.getChatRecordIds());
        shareChatVO.setChatRecordList(chatRecordList);
        return shareChatVO;
    }

    @Override
    public JSONObject cancelChatMessage(String id, String chatId) {
        // 与 Python 版 CancelWorkflowView 一致：向该会话下所有运行中的工作流发送取消信号，
        // 没有运行中的工作流也返回成功（幂等）。
        workflowRunRegistry.cancelByChatId(chatId);
        JSONObject result = new JSONObject();
        result.put("status", "cancelled");
        result.put("chat_id", chatId);
        result.put("chatId", chatId);
        return result;
    }

}
