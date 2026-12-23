package com.maxkb4j.chat.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.service.IPortalApplicationApi;
import com.maxkb4j.application.vo.PortalApplicationCategoryVO;
import com.maxkb4j.application.vo.PortalApplicationConversationVO;
import com.maxkb4j.application.vo.PortalApplicationVO;
import com.maxkb4j.application.vo.PortalConversationVO;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.util.StpKit;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 门户（portal）接口编排：解析当前对话用户身份并委托 {@link IPortalApplicationApi}。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ChatPortalService {

    /**
     * 分页 size 上限，防止单请求拉全表
     */
    private static final int MAX_PAGE_SIZE = 100;

    private final IPortalApplicationApi portalApplicationApi;

    public List<PortalApplicationCategoryVO> categories() {
        return portalApplicationApi.listCategories(currentUserId(), authenticated());
    }

    public IPage<PortalApplicationVO> applications(int currentPage, int pageSize, Map<String, String> query) {
        return portalApplicationApi.pageApplications(currentPage, clampPageSize(pageSize),
                param(query, "name"), categoryId(query), currentUserId(), authenticated());
    }

    public IPage<PortalApplicationConversationVO> historicalConversations(int currentPage, int pageSize,
                                                                         Map<String, String> query) {
        return portalApplicationApi.pageHistoricalConversations(currentPage, clampPageSize(pageSize),
                param(query, "name"), categoryId(query), currentUserId(), authenticated());
    }

    public IPage<PortalConversationVO> conversations(String applicationId, int currentPage, int pageSize,
                                                    Map<String, String> query) {
        return portalApplicationApi.pageConversations(applicationId, currentPage, clampPageSize(pageSize),
                param(query, "abstract"), currentUserId(), authenticated());
    }

    private String currentUserId() {
        return StpKit.USER.isLogin() ? StpKit.USER.getLoginIdAsString() : null;
    }

    /**
     * 是否为登录态对话用户：匿名令牌仅可见公开应用。
     */
    private boolean authenticated() {
        Object chatUserType = StpKit.USER.getExtra("chatUserType");
        return chatUserType != null && !ChatUserType.ANONYMOUS_USER.getKey().equals(chatUserType.toString());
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
