package com.maxkb4j.knowledge.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.constant.ResourceType;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.knowledge.dto.KnowledgeQuery;
import com.maxkb4j.knowledge.dto.KnowledgeSimple;
import com.maxkb4j.knowledge.dto.ProblemBatchAssociation;
import com.maxkb4j.knowledge.dto.WebKnowledgeDTO;
import com.maxkb4j.knowledge.entity.*;
import com.maxkb4j.knowledge.event.CreateWebDocsEvent;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import com.maxkb4j.knowledge.mapper.ParagraphMapper;
import com.maxkb4j.knowledge.mapper.ProblemMapper;
import com.maxkb4j.knowledge.mapper.ProblemParagraphMapper;
import com.maxkb4j.knowledge.service.IDocumentService;
import com.maxkb4j.knowledge.service.IKnowledgeActionInternalService;
import com.maxkb4j.knowledge.service.IKnowledgeService;
import com.maxkb4j.knowledge.service.IKnowledgeVersionService;
import com.maxkb4j.knowledge.service.ITagService;
import com.maxkb4j.knowledge.store.IDataStore;
import com.maxkb4j.knowledge.vo.KnowledgeListVO;
import com.maxkb4j.knowledge.vo.KnowledgeVO;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.dto.TargetResource;
import com.maxkb4j.system.service.IChatUserAuthorizeApi;
import com.maxkb4j.system.service.IResourceMappingApi;
import com.maxkb4j.user.service.IUserGroupResourcePermissionApi;
import com.maxkb4j.user.service.IUserResourcePermissionApi;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识库核心服务
 * 负责知识库的CRUD、权限映射、资源映射等
 *
 * @author tarzan
 * @date 2024-12-25 16:00:15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl extends ServiceImpl<KnowledgeMapper, KnowledgeEntity> implements IKnowledgeService {

    /**
     * 批量删除分块大小：每个分块一个独立短事务并独立清理向量库，避免大批量删除时
     * 长事务持有连接/锁、或单条超大 IN/DELETE 触发数据库超时。
     */
    private static final int DELETE_CHUNK_SIZE = 200;

    /**
     * 知识库 meta 中控制是否开启访问授权的开关。
     */
    private static final String META_AUTHENTICATION = "authentication";

    private final ProblemMapper problemMapper;
    private final ParagraphMapper paragraphMapper;
    private final ProblemParagraphMapper problemParagraphMapper;
    private final IDocumentService documentService;
    private final IUserResourcePermissionApi userResourcePermissionApi;
    private final IUserGroupResourcePermissionApi userGroupResourcePermissionApi;
    private final IChatUserAuthorizeApi chatUserAuthorizeApi;
    private final DataPermissionSupport dataPermissionSupport;
    private final ApplicationEventPublisher eventPublisher;
    private final IDataStore compositeStore;
    private final IKnowledgeActionInternalService knowledgeActionService;
    private final IKnowledgeVersionService knowledgeVersionService;
    private final IResourceMappingApi resourceMappingApi;
    private final ITagService tagService;
    private final UserContext userContext;
    private final PlatformTransactionManager transactionManager;
    private TransactionTemplate transactionTemplate;

    @PostConstruct
    private void initTransactionTemplate() {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }


    @Override
    public IPage<KnowledgeVO> pageList(Page<KnowledgeVO> knowledgePage, KnowledgeQuery query) {
        dataPermissionSupport.fill(query, AuthTargetType.KNOWLEDGE);
        IPage<KnowledgeVO> result = baseMapper.pageList(knowledgePage, query);
        result.getRecords().forEach(item -> item.setWorkspaceId(AppConst.DEFAULT_ID));
        return result;
    }


    public KnowledgeVO getKnowledgeById(String id) {
        KnowledgeEntity entity = baseMapper.selectById(id);
        if (Objects.isNull(entity)) {
            return null;
        }
        return BeanUtil.copy(entity, KnowledgeVO.class);
    }

    @Override
    public boolean isExternalServiceEnabled(String knowledgeId) {
        KnowledgeEntity knowledge = baseMapper.selectById(knowledgeId);
        return knowledge == null || knowledge.getExternalService() == null
                || !knowledge.getExternalService().getBooleanValue("enabled");
    }

    /**
     * 按知识库授权开关过滤可检索的知识库ID，保持入参顺序。
     *
     * <ul>
     *   <li>{@code meta.authentication} 非 true（缺省、false）时不过滤；</li>
     *   <li>为 true 时，仅保留该用户有直接授权或用户组授权的知识库；</li>
     *   <li>匿名访客不查询任何授权，只能访问未开授权的知识库。</li>
     * </ul>
     *
     * @param userId    当前用户ID，匿名或为空时视为无授权
     * @param chatUserType 用户类型
     */
    @Override
    public List<String> filterKnowledgeIds(List<String> knowledgeIds, ChatUserType chatUserType, String userId) {
        if (CollectionUtils.isEmpty(knowledgeIds)) {
            return Collections.emptyList();
        }
        Set<String> authenticatedIds = this.lambdaQuery()
                .select(KnowledgeEntity::getId, KnowledgeEntity::getMeta)
                .in(KnowledgeEntity::getId, knowledgeIds)
                .list()
                .stream()
                .filter(entity -> entity.getMeta() != null
                        && entity.getMeta().getBooleanValue(META_AUTHENTICATION))
                .map(KnowledgeEntity::getId)
                .collect(Collectors.toSet());
        if (authenticatedIds.isEmpty()) {
            return knowledgeIds;
        }
        Set<String> authorizedIds = ChatUserType.ANONYMOUS_USER.equals(chatUserType) || !StringUtils.hasText(userId)
                ? Set.of()
                : authorizedKnowledgeIds(chatUserType, userId);
        return knowledgeIds.stream()
                .filter(id -> !authenticatedIds.contains(id) || authorizedIds.contains(id))
                .toList();
    }

    /**
     * 用户已授权的知识库ID：对话用户（个人 + 用户组）与系统用户（直接授权 + 用户组授权）取并集。
     */
    private Set<String> authorizedKnowledgeIds(ChatUserType chatUserType, String userId) {
        Set<String> authorizedIds = new HashSet<>();
        if (ChatUserType.CHAT_USER.equals(chatUserType)) {
            authorizedIds.addAll(chatUserAuthorizeApi.listAuthorizedResourceIds(userId, AuthTargetType.KNOWLEDGE));
        }
        if (ChatUserType.SYSTEM_USER.equals(chatUserType)) {
            authorizedIds.addAll(userResourcePermissionApi.getTargetIds(AuthTargetType.KNOWLEDGE, userId, Permission.VIEW));
            authorizedIds.addAll(userGroupResourcePermissionApi.getTargetIds(AuthTargetType.KNOWLEDGE, userId, Permission.VIEW));
        }
        return authorizedIds;
    }


    public List<ParagraphEntity> getParagraphByProblemId(String knowledgeId, String problemId) {
        // 按路径中的 knowledgeId 过滤关联行，防止持 A 库权限的用户用 B 库的 problemId 跨库读取段落
        List<ProblemParagraphEntity> list = problemParagraphMapper.selectList(Wrappers.<ProblemParagraphEntity>lambdaQuery()
                .select(ProblemParagraphEntity::getParagraphId)
                .eq(ProblemParagraphEntity::getKnowledgeId, knowledgeId)
                .eq(ProblemParagraphEntity::getProblemId, problemId));
        if (!CollectionUtils.isEmpty(list)) {
            List<String> paragraphIds = list.stream().map(ProblemParagraphEntity::getParagraphId).toList();
            return paragraphMapper.selectByIds(paragraphIds);
        }
        return Collections.emptyList();
    }


    public Boolean deleteById(String id) {
        return deleteKnowledge(List.of(id));
    }

    public Boolean delMulApplication(List<String> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return false;
        }
        dataPermissionSupport.checkManagePermission(AuthTargetType.KNOWLEDGE, idList);
        return deleteKnowledge(idList);
    }

    /**
     * 批量删除知识库（单删同样走此路径）：
     * <ul>
     *   <li>关系型清理按 {@link #DELETE_CHUNK_SIZE} 分块，每块一个独立短事务，避免长事务占连接/锁导致超时；</li>
     *   <li>向量/全文库清理在关系型事务提交后执行——派生数据不在关系型事务内，避免大 embedding 表 DELETE
     *       被裹进事务而触发数据库超时；失败仅记日志（主行已删，孤儿向量无害且删除幂等）。</li>
     * </ul>
     */
    private Boolean deleteKnowledge(List<String> idList) {
        boolean removed = false;
        for (List<String> chunk : CollUtil.split(idList, DELETE_CHUNK_SIZE)) {
            Boolean chunkRemoved = transactionTemplate.execute(status -> deleteKnowledgeRelational(chunk));
            removed |= Boolean.TRUE.equals(chunkRemoved);
            try {
                compositeStore.deleteByKnowledgeIds(chunk);
            } catch (Exception e) {
                log.error("Delete vector store for knowledge chunk failed, relational rows already removed. ids={}, error={}", chunk, e.getMessage(), e);
            }
        }
        return removed;
    }

    /**
     * 单块关系型清理：用 {@code IN (...)} 合并所有按 knowledgeId 过滤的删除，从一次一条降到一次一块。
     */
    private boolean deleteKnowledgeRelational(List<String> chunk) {
        problemParagraphMapper.delete(Wrappers.<ProblemParagraphEntity>lambdaQuery().in(ProblemParagraphEntity::getKnowledgeId, chunk));
        problemMapper.delete(Wrappers.<ProblemEntity>lambdaQuery().in(ProblemEntity::getKnowledgeId, chunk));
        paragraphMapper.delete(Wrappers.<ParagraphEntity>lambdaQuery().in(ParagraphEntity::getKnowledgeId, chunk));
        documentService.deleteByKnowledgeIds(chunk);
        knowledgeVersionService.lambdaUpdate().in(KnowledgeVersionEntity::getKnowledgeId, chunk).remove();
        knowledgeActionService.lambdaUpdate().in(KnowledgeActionEntity::getKnowledgeId, chunk).remove();
        userResourcePermissionApi.remove(AuthTargetType.KNOWLEDGE, chunk);
        resourceMappingApi.deleteBySourceIds(ResourceType.KNOWLEDGE, chunk);
        tagService.lambdaUpdate().in(TagEntity::getKnowledgeId, chunk).remove();
        return this.removeByIds(chunk);
    }


    @Transactional(rollbackFor = Exception.class)
    public KnowledgeEntity createKnowledge(KnowledgeEntity knowledge) {
        knowledge.setUserId(userContext.getUserId());
        if (knowledge.getMeta() == null) {
            knowledge.setMeta(new JSONObject());
        }
        if (knowledge.getWorkFlow() == null) {
            knowledge.setWorkFlow(new JSONObject());
        }
        this.save(knowledge);
        userResourcePermissionApi.ownerSave(AuthTargetType.KNOWLEDGE, knowledge.getId(), knowledge.getUserId());
        saveResourceMappings(knowledge);
        return knowledge;
    }

    @Transactional(rollbackFor = Exception.class)
    public KnowledgeEntity createKnowledgeWeb(WebKnowledgeDTO knowledge) {
        knowledge.setMeta(new JSONObject(Map.of("sourceUrl", knowledge.getSourceUrl(), "selector", knowledge.getSelector())));
        createKnowledge(knowledge);
        // 使用事件驱动异步处理，确保事务提交后再执行
        eventPublisher.publishEvent(new CreateWebDocsEvent(
                this,
                knowledge.getId(),
                knowledge.getSourceUrl(),
                knowledge.getSelector()
        ));
        return knowledge;
    }


    public List<KnowledgeListVO> listKnowledge(KnowledgeQuery query) {
        dataPermissionSupport.fill(query, AuthTargetType.KNOWLEDGE);
        return baseMapper.listKnowledge(query);
    }

    @Override
    public List<KnowledgeSimple> listSimpleKnowledgeByIds(List<String> knowledgeIds) {
        List<KnowledgeEntity> list = this.lambdaQuery()
                .select(KnowledgeEntity::getId, KnowledgeEntity::getName, KnowledgeEntity::getDesc, KnowledgeEntity::getType)
                .in(KnowledgeEntity::getId, knowledgeIds)
                .orderByDesc(KnowledgeEntity::getCreateTime)
                .list();
        return BeanUtil.copyList(list, KnowledgeSimple.class);
    }


    public void saveResourceMappings(KnowledgeEntity knowledge) {
        List<String> modelIds = new ArrayList<>();
        modelIds.add(knowledge.getEmbeddingModelId());
        List<String> toolIds = new ArrayList<>();
        JSONObject workFlow = knowledge.getWorkFlow();
        if (workFlow != null && workFlow.containsKey("nodes")) {
            JSONArray nodes = workFlow.getJSONArray("nodes");
            if (nodes != null) {
                for (int i = 0; i < nodes.size(); i++) {
                    JSONObject node = nodes.getJSONObject(i);
                    JSONObject properties = node.getJSONObject("properties");
                    if (properties != null && properties.containsKey("nodeData")) {
                        JSONObject nodeData = properties.getJSONObject("nodeData");
                        if (nodeData != null && nodeData.containsKey("toolLibId")) {
                            toolIds.add(nodeData.getString("toolLibId"));
                        }
                        if (nodeData != null && nodeData.containsKey("mcpToolId")) {
                            toolIds.add(nodeData.getString("mcpToolId"));
                        }
                        if (nodeData != null && nodeData.containsKey("toolIds")) {
                            // toolIds 可能为 JSON null 或非数组值，逐个取字符串元素避免 NPE/CCE
                            Object toolIdsValue = nodeData.get("toolIds");
                            if (toolIdsValue instanceof JSONArray toolIdArray) {
                                for (int j = 0; j < toolIdArray.size(); j++) {
                                    String toolId = toolIdArray.getString(j);
                                    if (toolId != null) {
                                        toolIds.add(toolId);
                                    }
                                }
                            }
                        }
                        if (nodeData != null && nodeData.containsKey("modelId")) {
                            modelIds.add(nodeData.getString("modelId"));
                        }
                        if (nodeData != null && nodeData.containsKey("ttsModelId")) {
                            modelIds.add(nodeData.getString("ttsModelId"));
                        }
                        if (nodeData != null && nodeData.containsKey("sttModelId")) {
                            modelIds.add(nodeData.getString("sttModelId"));
                        }
                        if (nodeData != null && nodeData.containsKey("rerankerModelId")) {
                            modelIds.add(nodeData.getString("rerankerModelId"));
                        }
                    }
                }
            }
        }
        List<TargetResource> targets = new ArrayList<>();
        targets.addAll(toolIds.stream().map(id -> new TargetResource(id, ResourceType.TOOL)).toList());
        targets.addAll(modelIds.stream().filter(Objects::nonNull).map(id -> new TargetResource(id, ResourceType.MODEL)).toList());
        resourceMappingApi.relation(ResourceType.KNOWLEDGE, knowledge.getId(), targets);
    }

    /**
     * 更新知识库并同步保存资源映射关系。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateKnowledge(String id, KnowledgeEntity knowledge) {
        knowledge.setId(id);
        this.updateById(knowledge);
        this.saveResourceMappings(knowledge);
    }

    @Override
    public boolean moveToFolder(String knowledgeId, String folderId) {
        if (!StringUtils.hasText(knowledgeId) || !StringUtils.hasText(folderId)) {
            throw new ApiException("common.illegal.argument");
        }
        dataPermissionSupport.checkManagePermission(AuthTargetType.KNOWLEDGE, List.of(knowledgeId));
        return this.lambdaUpdate()
                .set(KnowledgeEntity::getFolderId, folderId)
                .eq(KnowledgeEntity::getId, knowledgeId)
                .update();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchAssociation(ProblemBatchAssociation dto) {
        if (dto == null || CollectionUtils.isEmpty(dto.getProblemIdList())
                || CollectionUtils.isEmpty(dto.getParagraphList())) {
            return false;
        }
        List<String> problemIds = dto.getProblemIdList().stream()
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        List<ProblemBatchAssociation.Paragraph> paragraphs = dto.getParagraphList().stream()
                .filter(Objects::nonNull)
                .filter(p -> StringUtils.hasText(p.getParagraphId()))
                .filter(p -> StringUtils.hasText(p.getDocumentId()))
                .toList();
        if (problemIds.isEmpty() || paragraphs.isEmpty()) {
            return false;
        }

        // 接口未传 knowledgeId：以问题归属反查知识库，并要求所有问题、段落同属该知识库，防止跨库关联
        Map<String, ProblemEntity> problemMap = problemMapper.selectByIds(problemIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(ProblemEntity::getId, p -> p, (a, b) -> a));
        if (problemMap.size() != problemIds.size()) {
            return false;
        }
        Set<String> knowledgeIds = problemMap.values().stream()
                .map(ProblemEntity::getKnowledgeId)
                .collect(Collectors.toSet());
        if (knowledgeIds.size() != 1 || knowledgeIds.iterator().next() == null) {
            return false;
        }
        String knowledgeId = knowledgeIds.iterator().next();

        List<String> paragraphIds = paragraphs.stream()
                .map(ProblemBatchAssociation.Paragraph::getParagraphId)
                .distinct()
                .toList();
        Map<String, ParagraphEntity> paragraphMap = paragraphMapper.selectByIds(paragraphIds).stream()
                .filter(Objects::nonNull)
                .filter(p -> knowledgeId.equals(p.getKnowledgeId()))
                .collect(Collectors.toMap(ParagraphEntity::getId, p -> p, (a, b) -> a));
        if (paragraphMap.size() != paragraphIds.size()) {
            return false;
        }
        for (ProblemBatchAssociation.Paragraph paragraph : paragraphs) {
            ParagraphEntity entity = paragraphMap.get(paragraph.getParagraphId());
            if (entity == null || !Objects.equals(paragraph.getDocumentId(), entity.getDocumentId())) {
                return false;
            }
        }

        dataPermissionSupport.checkManagePermission(AuthTargetType.KNOWLEDGE, List.of(knowledgeId));

        // 已存在的关联跳过，保证重复提交不会插入重复行
        Set<String> existingKeys = problemParagraphMapper.selectList(Wrappers.<ProblemParagraphEntity>lambdaQuery()
                        .select(ProblemParagraphEntity::getProblemId, ProblemParagraphEntity::getParagraphId)
                        .in(ProblemParagraphEntity::getProblemId, problemIds)
                        .in(ProblemParagraphEntity::getParagraphId, paragraphIds))
                .stream()
                .filter(Objects::nonNull)
                .map(mapping -> mapping.getProblemId() + ":" + mapping.getParagraphId())
                .collect(Collectors.toSet());

        Set<String> seenKeys = new HashSet<>();
        for (String problemId : problemIds) {
            for (ProblemBatchAssociation.Paragraph paragraph : paragraphs) {
                String key = problemId + ":" + paragraph.getParagraphId();
                if (existingKeys.contains(key) || !seenKeys.add(key)) {
                    continue;
                }
                ProblemParagraphEntity mapping = new ProblemParagraphEntity();
                mapping.setKnowledgeId(knowledgeId);
                mapping.setProblemId(problemId);
                mapping.setParagraphId(paragraph.getParagraphId());
                mapping.setDocumentId(paragraph.getDocumentId());
                problemParagraphMapper.insert(mapping);
            }
        }
        return true;
    }
}
