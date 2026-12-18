package com.maxkb4j.application.handler.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.application.entity.ApplicationChatRecordEntity;
import com.maxkb4j.application.handler.PostResponseHandler;
import com.maxkb4j.application.mapper.ApplicationChatMapper;
import com.maxkb4j.application.service.ApplicationChatUserStatsService;
import com.maxkb4j.application.service.IApplicationChatRecordInternalService;
import com.maxkb4j.application.service.impl.ChatHistory;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatRecordDTO;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Component
public class ChatPostHandler implements PostResponseHandler {

    /**
     * 未投票状态
     */
    private static final String VOTE_STATUS_NONE = "-1";
    /**
     * 会话摘要最大长度
     */
    private static final int SUMMARY_MAX_LENGTH = 50;

    private final ApplicationChatUserStatsService chatUserStatsService;
    private final ApplicationChatMapper chatMapper;
    private final ChatHistory chatHistory;
    private final IApplicationChatRecordInternalService chatRecordService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handler(ChatParams chatParams, ChatState chatState, ChatResponse chatResponse, long startTime) {
        String chatId = chatParams.getChatId();
        float runTime = (System.currentTimeMillis() - startTime) / 1000F;
        // chatRecord == null 表示新增对话记录，chatRecord != null 表示补充/覆盖已有记录
        saveChat(chatId, chatState, chatParams, true);
        ApplicationChatRecordEntity chatRecordEntity = buildChatRecordEntity(chatParams, chatResponse, runTime, chatHistory.load(chatId), null);
        ChatRecordDTO chatRecordDTO = BeanUtil.copy(chatRecordEntity, ChatRecordDTO.class);
        chatRecordService.saveOrUpdate(chatRecordEntity);
        registerAfterCommit(() -> chatHistory.append(chatId, chatRecordDTO));
    }

    /**
     * 构建本轮对话记录实体：区分"补充上轮记录"与"新记录"两种场景
     */
    private ApplicationChatRecordEntity buildChatRecordEntity(ChatParams chatParams,
                                                              ChatResponse chatResponse, float runTime,
                                                              List<ChatRecordDTO> chatRecordList, ChatRecordDTO chatRecord) {
        int messageTokens = chatResponse.getMessageTokens();
        int answerTokens = chatResponse.getAnswerTokens();
        ApplicationChatRecordEntity chatRecordEntity = new ApplicationChatRecordEntity();
        // 上游已保证 chatRecordId 非空；兜底生成，确保缓存中的记录 id 不为 null
        chatRecordEntity.setId(StringUtils.isNotBlank(chatParams.getChatRecordId())
                ? chatParams.getChatRecordId() : IdWorker.get32UUID());
        chatRecordEntity.setChatId(chatParams.getChatId());
        chatRecordEntity.setProblemText("");
        chatRecordEntity.setAnswerTextList(new JSONArray());
        chatRecordEntity.setAnswerText("");
        chatRecordEntity.setQuestion(chatParams.getMessage());
        chatRecordEntity.setDetails(chatResponse.getRunDetails());
        // 表单暂停时保存上下文快照，续跑时由 ChatFlowServiceImpl 读回交给引擎恢复
        Map<String, Object> workflowContext = chatResponse.getWorkflowContext();
        chatRecordEntity.setWorkflowContext(workflowContext == null ? null : new JSONObject(workflowContext));
        chatRecordEntity.setImproveParagraphIdList(List.of());
        chatRecordEntity.setMessageTokens(messageTokens);
        chatRecordEntity.setAnswerTokens(answerTokens);
        chatRecordEntity.setCost(messageTokens + answerTokens);
        if (chatRecord != null) {
            // 补充/覆盖已有记录：运行时间累加
            chatRecordEntity.setIndex(chatRecord.getIndex());
            chatRecordEntity.setRunTime(runTime + chatRecord.getRunTime());
            chatRecordEntity.setVoteStatus(chatRecord.getVoteStatus());
        } else {
            // 新记录：索引取决于缓存中已有记录数（缓存丢失时回退为 0）
            chatRecordEntity.setIndex(CollectionUtils.isNotEmpty(chatRecordList) ? chatRecordList.size() + 1 : 0);
            chatRecordEntity.setRunTime(runTime);
            chatRecordEntity.setVoteStatus(VOTE_STATUS_NONE);
        }
        Date now = new Date();
        chatRecordEntity.setCreateTime(now);
        return chatRecordEntity;
    }

    /**
     * 保存/更新会话：新会话插入，已存在则 chat_record_count 原子自增（不依赖缓存计数，避免缓存丢失后写错）；
     * 仅新增对话记录时计数，修改/覆盖已有记录时不重复计数。
     * <p>
     * 单条 INSERT ... ON CONFLICT 原子完成"插入或自增"：PostgreSQL 中 INSERT 唯一键冲突会中止整个事务，
     * 同一事务内 catch 后回退 UPDATE 无法执行（"current transaction is aborted"），故不能用"先查/先插、冲突再更新"的写法。
     * </p>
     */
    private void saveChat(String chatId, ChatState chatState, ChatParams chatParams, boolean isNewRecord) {
        // 补充/覆盖已存在的对话记录时，会话必然已创建，直接返回，避免重复累加 chat_record_count
        if (!isNewRecord) {
            return;
        }
        // 原子自增，避免并发"读-改-写"丢失更新；统计行已由 visitCountOver 确保存在
        chatUserStatsService.incrementAccessNum(chatState.getChatUserId(), chatState.getAppId());
        ApplicationChatEntity chatEntity = new ApplicationChatEntity();
        chatEntity.setId(chatId);
        chatEntity.setApplicationId(chatState.getAppId());
        // problemText 理论上已被上游校验非空（@NotBlank）；此处兜底判空，防御手工构建 ChatParams
        // 的内部调用链（如 AgentExecutor、OpenAI 兼容接口）绕过校验传入 null
        String overview = chatParams.getMessage().getContent() == null ? "" : chatParams.getMessage().getContent();
        String problemOverview = overview.length() > SUMMARY_MAX_LENGTH ? overview.substring(0, SUMMARY_MAX_LENGTH) : overview;
        chatEntity.setSummary(problemOverview);
        chatEntity.setChatUserId(chatState.getChatUserId());
        ChatUserType chatUserType = chatState.getChatUserType();
        chatEntity.setChatUserType(chatUserType == null ? ChatUserType.CHAT_USER.getKey() : chatUserType.getKey());
        chatEntity.setIsDeleted(false);
        chatEntity.setAsker(chatState.getChatUser());
        chatEntity.setMeta(chatState.getChatVariable());
        chatEntity.setStarNum(0);
        chatEntity.setTrampleNum(0);
        chatEntity.setChatRecordCount(1);
        chatEntity.setMarkSum(0);
        chatEntity.setIpAddress(chatState.getIpAddress());
        chatEntity.setSource(new JSONObject(Map.of("type", chatState.getSource())));
        chatMapper.insertOrIncrementRecordCount(chatEntity);
    }

    /**
     * 事务提交后再执行缓存写入，回滚时不留"幽灵回答"；无事务上下文时（如测试直调）立即执行
     */
    private void registerAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}

