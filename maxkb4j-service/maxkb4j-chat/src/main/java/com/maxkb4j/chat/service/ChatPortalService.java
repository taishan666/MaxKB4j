package com.maxkb4j.chat.service;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.service.IPortalApplicationApi;
import com.maxkb4j.application.vo.PortalApplicationCategoryVO;
import com.maxkb4j.application.vo.PortalApplicationConversationVO;
import com.maxkb4j.application.vo.PortalApplicationVO;
import com.maxkb4j.application.vo.PortalConversationVO;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.StpKit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 门户（portal）接口编排：解析当前对话用户身份并委托 {@link IPortalApplicationApi}。
 *
 * @author tarzan
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatPortalService {

    /**
     * 分页 size 上限，防止单请求拉全表
     */
    private static final int MAX_PAGE_SIZE = 100;

    private final IPortalApplicationApi portalApplicationApi;

    public List<PortalApplicationCategoryVO> categories() {
        PortalIdentity identity = currentIdentity();
        return portalApplicationApi.listCategories(identity.userId(), identity.authenticated());
    }

    public IPage<PortalApplicationVO> applications(int currentPage, int pageSize, Map<String, String> query) {
        PortalIdentity identity = currentIdentity();
        return portalApplicationApi.pageApplications(currentPage, clampPageSize(pageSize),
                param(query, "name"), categoryId(query), identity.userId(), identity.authenticated());
    }

    public IPage<PortalApplicationConversationVO> historicalConversations(int currentPage, int pageSize,
                                                                         Map<String, String> query) {
        PortalIdentity identity = currentIdentity();
        return portalApplicationApi.pageHistoricalConversations(currentPage, clampPageSize(pageSize),
                param(query, "name"), categoryId(query), identity.userId(), identity.authenticated());
    }

    public IPage<PortalConversationVO> conversations(String applicationId, int currentPage, int pageSize,
                                                    Map<String, String> query) {
        PortalIdentity identity = currentIdentity();
        return portalApplicationApi.pageConversations(applicationId, currentPage, clampPageSize(pageSize),
                param(query, "abstract"), identity.userId(), identity.authenticated());
    }

    /**
     * 安全解析对话用户身份：门户接口支持匿名访问，令牌缺失、无效或过期时降级为匿名（仅可见公开应用）。
     */
    private PortalIdentity currentIdentity() {
        if (StringUtils.isBlank(StpKit.USER.getTokenValue())) {
            return PortalIdentity.ANONYMOUS;
        }
        try {
            if (!StpKit.USER.isLogin()) {
                return PortalIdentity.ANONYMOUS;
            }
            String userId = StpKit.USER.getLoginIdAsString();
            Object chatUserType = StpKit.USER.getExtra(ChatUserAuth.CHAT_USER_TYPE);
            boolean authenticated = chatUserType != null
                    && !ChatUserType.ANONYMOUS_USER.getKey().equals(chatUserType.toString());
            return new PortalIdentity(userId, authenticated);
        } catch (NotLoginException | SaJwtException e) {
            log.debug("门户接口解析对话用户身份失败，按匿名处理: {}", e.getMessage());
            return PortalIdentity.ANONYMOUS;
        }
    }

    private record PortalIdentity(String userId, boolean authenticated) {
        private static final PortalIdentity ANONYMOUS = new PortalIdentity(null, false);
    }

    private int clampPageSize(int pageSize) {
        return Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
    }

    private String param(Map<String, String> query, String key) {
        return query == null ? null : query.get(key);
    }

    /**
     * 门户分类ID：兼容 MaxKB 的 category_id 与驼峰 categoryId。
     */
    private String categoryId(Map<String, String> query) {
        String categoryId = param(query, "category_id");
        return StringUtils.isNotBlank(categoryId) ? categoryId : param(query, "categoryId");
    }
}
