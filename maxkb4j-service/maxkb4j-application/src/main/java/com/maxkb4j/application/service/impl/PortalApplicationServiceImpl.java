package com.maxkb4j.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.entity.ApplicationAccessTokenEntity;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.entity.PortalCategoryApplicationEntity;
import com.maxkb4j.application.entity.PortalCategoryEntity;
import com.maxkb4j.application.mapper.ApplicationMapper;
import com.maxkb4j.application.mapper.PortalCategoryApplicationMapper;
import com.maxkb4j.application.mapper.PortalCategoryMapper;
import com.maxkb4j.application.service.IApplicationAccessTokenService;
import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.application.service.IPortalApplicationApi;
import com.maxkb4j.application.vo.PortalApplicationCategoryVO;
import com.maxkb4j.application.vo.PortalApplicationConversationVO;
import com.maxkb4j.application.vo.PortalApplicationVO;
import com.maxkb4j.application.vo.PortalConversationVO;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.service.IChatUserAuthorizeApi;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 门户应用查询实现：仅返回已发布、已上架门户且对当前对话用户授权的应用。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class PortalApplicationServiceImpl extends ServiceImpl<ApplicationMapper, ApplicationEntity> implements IPortalApplicationApi {

    /**
     * 每个应用在历史会话分页中附带的最近会话条数
     */
    private static final int RECENT_CONVERSATION_LIMIT = 5;

    private final IApplicationAccessTokenService accessTokenService;
    private final IApplicationChatService applicationChatService;
    private final PortalCategoryMapper portalCategoryMapper;
    private final PortalCategoryApplicationMapper portalCategoryApplicationMapper;
    private final IChatUserAuthorizeApi chatUserAuthorizeApi;

    @Override
    public List<PortalApplicationCategoryVO> listCategories(String userId, boolean authenticated) {
        List<String> applicationIds = portalApplicationIds(userId, authenticated);
        List<PortalApplicationCategoryVO> categories = new ArrayList<>();
        categories.add(buildCategory(null, I18nUtil.get("portal.category.all"), applicationIds.size()));
        if (applicationIds.isEmpty()) {
            return categories;
        }
        Map<String, Integer> countMap = countByCategory(applicationIds);
        if (countMap.isEmpty()) {
            return categories;
        }
        List<PortalCategoryEntity> categoryEntities = portalCategoryMapper.selectList(Wrappers.<PortalCategoryEntity>lambdaQuery()
                .select(PortalCategoryEntity::getId, PortalCategoryEntity::getName)
                .in(PortalCategoryEntity::getId, countMap.keySet())
                .orderByAsc(PortalCategoryEntity::getSortOrder)
                .orderByAsc(PortalCategoryEntity::getCreateTime)
                .orderByAsc(PortalCategoryEntity::getId));
        for (PortalCategoryEntity category : categoryEntities) {
            int count = countMap.getOrDefault(category.getId(), 0);
            if (count > 0) {
                categories.add(buildCategory(category.getId(), category.getName(), count));
            }
        }
        return categories;
    }

    @Override
    public IPage<PortalApplicationVO> pageApplications(int currentPage, int pageSize, String name, String categoryId,
                                                       String userId, boolean authenticated) {
        List<String> applicationIds = portalApplicationIds(userId, authenticated);
        LambdaQueryWrapper<ApplicationEntity> wrapper = portalApplicationWrapper(applicationIds, name, categoryId);
        if (wrapper == null) {
            return new Page<>(currentPage, pageSize, 0);
        }
        wrapper.select(ApplicationEntity::getId, ApplicationEntity::getName, ApplicationEntity::getDesc,
                ApplicationEntity::getIcon, ApplicationEntity::getType, ApplicationEntity::getDialogueNumber,
                ApplicationEntity::getPrologue, ApplicationEntity::getIsPublish, ApplicationEntity::getIsPortal);
        Page<ApplicationEntity> page = this.page(new Page<>(currentPage, pageSize), wrapper);
        return BeanUtil.copyPage(page, this::toApplicationVO);
    }

    @Override
    public IPage<PortalApplicationConversationVO> pageHistoricalConversations(int currentPage, int pageSize, String name,
                                                                              String categoryId, String userId,
                                                                              boolean authenticated) {
        List<String> applicationIds = portalApplicationIds(userId, authenticated);
        LambdaQueryWrapper<ApplicationEntity> wrapper = portalApplicationWrapper(applicationIds, name, categoryId);
        if (wrapper == null) {
            return new Page<>(currentPage, pageSize, 0);
        }
        wrapper.select(ApplicationEntity::getId, ApplicationEntity::getName, ApplicationEntity::getIcon);
        Page<ApplicationEntity> page = this.page(new Page<>(currentPage, pageSize), wrapper);
        List<String> pageApplicationIds = page.getRecords().stream().map(ApplicationEntity::getId).toList();
        Map<String, List<PortalConversationVO>> recentMap = new LinkedHashMap<>();
        Map<String, Integer> countMap = new HashMap<>();
        if (!pageApplicationIds.isEmpty()) {
            List<ApplicationChatEntity> chats = applicationChatService.lambdaQuery()
                    .select(ApplicationChatEntity::getId, ApplicationChatEntity::getApplicationId,
                            ApplicationChatEntity::getSummary, ApplicationChatEntity::getCreateTime,
                            ApplicationChatEntity::getUpdateTime)
                    .eq(ApplicationChatEntity::getChatUserId, userId)
                    .eq(ApplicationChatEntity::getIsDeleted, false)
                    .in(ApplicationChatEntity::getApplicationId, pageApplicationIds)
                    .orderByDesc(ApplicationChatEntity::getUpdateTime)
                    .orderByAsc(ApplicationChatEntity::getId)
                    .list();
            for (ApplicationChatEntity chat : chats) {
                countMap.merge(chat.getApplicationId(), 1, Integer::sum);
                List<PortalConversationVO> recent = recentMap.computeIfAbsent(chat.getApplicationId(), key -> new ArrayList<>());
                if (recent.size() < RECENT_CONVERSATION_LIMIT) {
                    recent.add(toConversationVO(chat));
                }
            }
        }
        return BeanUtil.copyPage(page, application -> {
            PortalApplicationConversationVO vo = new PortalApplicationConversationVO();
            vo.setId(application.getId());
            vo.setName(application.getName());
            vo.setIcon(application.getIcon());
            vo.setConversations(recentMap.getOrDefault(application.getId(), List.of()));
            vo.setCount(countMap.getOrDefault(application.getId(), 0));
            return vo;
        });
    }

    @Override
    public IPage<PortalConversationVO> pageConversations(String applicationId, int currentPage, int pageSize,
                                                         String chatAbstract, String userId, boolean authenticated) {
        Set<String> authorizedIds = authorizedApplicationIds(userId, authenticated);
        if (StringUtils.isBlank(applicationId) || !authorizedIds.contains(applicationId)) {
            throw new ApiException("portal.application.not.authorized");
        }
        LambdaQueryWrapper<ApplicationChatEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.select(ApplicationChatEntity::getId, ApplicationChatEntity::getSummary,
                        ApplicationChatEntity::getCreateTime, ApplicationChatEntity::getUpdateTime)
                .eq(ApplicationChatEntity::getApplicationId, applicationId)
                .eq(ApplicationChatEntity::getChatUserId, userId)
                .eq(ApplicationChatEntity::getIsDeleted, false)
                .like(StringUtils.isNotBlank(chatAbstract), ApplicationChatEntity::getSummary, chatAbstract)
                .orderByDesc(ApplicationChatEntity::getUpdateTime)
                .orderByAsc(ApplicationChatEntity::getId);
        Page<ApplicationChatEntity> page = applicationChatService.page(new Page<>(currentPage, pageSize), wrapper);
        return BeanUtil.copyPage(page, this::toConversationVO);
    }

    /**
     * 当前对话用户可见的门户应用ID（已发布 + 已上架门户 + 已授权）。
     */
    private List<String> portalApplicationIds(String userId, boolean authenticated) {
        Set<String> authorizedIds = authorizedApplicationIds(userId, authenticated);
        if (authorizedIds.isEmpty()) {
            return List.of();
        }
        return this.lambdaQuery()
                .select(ApplicationEntity::getId)
                .eq(ApplicationEntity::getIsPublish, true)
                .eq(ApplicationEntity::getIsPortal, true)
                .in(ApplicationEntity::getId, authorizedIds)
                .list()
                .stream()
                .map(ApplicationEntity::getId)
                .toList();
    }

    /**
     * 授权过滤：公开应用（无需登录）+ 登录认证应用（需个人或用户组授权）。
     * <p>匿名用户或非对话用户仅可见公开应用。</p>
     */
    private Set<String> authorizedApplicationIds(String userId, boolean authenticated) {
        List<ApplicationAccessTokenEntity> tokens = accessTokenService.lambdaQuery()
                .select(ApplicationAccessTokenEntity::getApplicationId, ApplicationAccessTokenEntity::getAuthentication)
                .eq(ApplicationAccessTokenEntity::getIsActive, true)
                .list();
        Set<String> publicIds = new HashSet<>();
        Set<String> authedIds = new HashSet<>();
        for (ApplicationAccessTokenEntity token : tokens) {
            if (token.getApplicationId() == null) {
                continue;
            }
            if (Boolean.TRUE.equals(token.getAuthentication())) {
                authedIds.add(token.getApplicationId());
            } else {
                publicIds.add(token.getApplicationId());
            }
        }
        if (authedIds.isEmpty() || !authenticated || !chatUserAuthorizeApi.existsChatUser(userId)) {
            return publicIds;
        }
        Set<String> authorizedIds = chatUserAuthorizeApi.listAuthorizedResourceIds(userId, AuthTargetType.APPLICATION);
        Set<String> result = new HashSet<>(publicIds);
        for (String applicationId : authedIds) {
            if (authorizedIds.contains(applicationId)) {
                result.add(applicationId);
            }
        }
        return result;
    }

    /**
     * 门户应用查询条件；分类下无应用时返回 null（表示空结果）。
     */
    private LambdaQueryWrapper<ApplicationEntity> portalApplicationWrapper(List<String> applicationIds, String name,
                                                                           String categoryId) {
        if (applicationIds.isEmpty()) {
            return null;
        }
        LambdaQueryWrapper<ApplicationEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(ApplicationEntity::getIsPublish, true)
                .eq(ApplicationEntity::getIsPortal, true)
                .in(ApplicationEntity::getId, applicationIds)
                .like(StringUtils.isNotBlank(name), ApplicationEntity::getName, name)
                .orderByDesc(ApplicationEntity::getCreateTime)
                .orderByAsc(ApplicationEntity::getId);
        if (StringUtils.isNotBlank(categoryId)) {
            List<String> linkedApplicationIds = portalCategoryApplicationMapper.selectList(
                            Wrappers.<PortalCategoryApplicationEntity>lambdaQuery()
                                    .select(PortalCategoryApplicationEntity::getApplicationId)
                                    .eq(PortalCategoryApplicationEntity::getCategoryId, categoryId))
                    .stream()
                    .map(PortalCategoryApplicationEntity::getApplicationId)
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .toList();
            if (linkedApplicationIds.isEmpty()) {
                return null;
            }
            wrapper.in(ApplicationEntity::getId, linkedApplicationIds);
        }
        return wrapper;
    }

    /**
     * 统计每个分类下的门户应用数量（按应用去重）。
     */
    private Map<String, Integer> countByCategory(List<String> applicationIds) {
        Map<String, Set<String>> categoryApplications = new HashMap<>();
        portalCategoryApplicationMapper.selectList(Wrappers.<PortalCategoryApplicationEntity>lambdaQuery()
                        .select(PortalCategoryApplicationEntity::getCategoryId,
                                PortalCategoryApplicationEntity::getApplicationId)
                        .in(PortalCategoryApplicationEntity::getApplicationId, applicationIds))
                .forEach(relation -> {
                    if (StringUtils.isNotBlank(relation.getCategoryId())) {
                        categoryApplications.computeIfAbsent(relation.getCategoryId(), key -> new HashSet<>())
                                .add(relation.getApplicationId());
                    }
                });
        Map<String, Integer> countMap = new HashMap<>();
        categoryApplications.forEach((categoryId, ids) -> countMap.put(categoryId, ids.size()));
        return countMap;
    }

    private PortalApplicationCategoryVO buildCategory(String id, String name, int total) {
        PortalApplicationCategoryVO vo = new PortalApplicationCategoryVO();
        vo.setId(id);
        vo.setName(name);
        vo.setTotal(total);
        return vo;
    }

    private PortalApplicationVO toApplicationVO(ApplicationEntity entity) {
        PortalApplicationVO vo = new PortalApplicationVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setDesc(entity.getDesc());
        vo.setIcon(entity.getIcon());
        vo.setType(entity.getType());
        vo.setDialogueNumber(entity.getDialogueNumber());
        vo.setPrologue(entity.getPrologue());
        vo.setIsPublish(entity.getIsPublish());
        vo.setIsPortal(entity.getIsPortal());
        return vo;
    }

    private PortalConversationVO toConversationVO(ApplicationChatEntity entity) {
        PortalConversationVO vo = new PortalConversationVO();
        vo.setId(entity.getId());
        vo.setChatAbstract(entity.getSummary());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
