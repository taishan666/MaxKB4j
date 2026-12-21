package com.maxkb4j.application.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.builder.ChatServiceBuilder;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.entity.*;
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
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.ClientIpResolver;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.service.IChatUserApi;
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
    private final ChatServiceBuilder chatServiceBuilder;
    private final UserContext userContext;
    private final IChatUserApi chatUserApi;
    private final ClientIpResolver clientIpResolver;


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
            if (chatParams.getPosition() != null) {
                // 带位置却不带记录 id：定位不到要续跑的记录，只能新建空快照记录整轮重跑。
                // 服务端不替调用方猜记录（可能续跑错会话），这里显式告警而不是静默降级。
                log.warn("续跑请求缺少对话记录 id，本次按全新运行处理, chatId=" + chatId);
            }
            chatParams.setChatRecordId(IdWorker.get32UUID());
            defaultChatRecordSave(chatParams);
        } else if(!chatRecordService.lambdaQuery()
                .eq(ApplicationChatRecordEntity::getId, chatRecordId)
                .eq(ApplicationChatRecordEntity::getChatId, chatId)
                .exists()){
            // 内部嵌套调用（子应用 / 触发器 / MCP）会自带预先生成的记录 id：记录尚未落库时补建，
            // 否则后续 updateChatRecord 无处可写、chatHistory.append 会拿到 null
            defaultChatRecordSave(chatParams);
        }
        ApplicationChatEntity chatEntity = ensureChat(chatId,chatState,chatParams.getMessage().getContent());
        chatState.setChatVariable(chatEntity.getMeta());
        IChatService chatService = chatServiceBuilder.getChatService(application.getType());
        // 非流式对话 / MCP tools/call 等调用方不传 callback，归一化为空回调，避免链路中 NPE
        ResultCallback<ChatMessageVO> safeCallback = callback != null ? callback : ResultCallback.noop();
        ChatResponse chatResponse = chatService.chatMessage(application, chatParams, chatState, safeCallback);
        updateChat(chatId,chatResponse.getChatVariable());
        updateChatRecord(chatParams,chatResponse);
        chatHistory.append(chatId,chatRecordService.getById(chatParams.getChatRecordId()));
        safeCallback.onComplete();
        return chatResponse;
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
        return new JSONObject(Map.of("chatId", chatId, "status", "cancelled"));
    }

}
