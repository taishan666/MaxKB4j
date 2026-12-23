package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.vo.PortalApplicationCategoryVO;
import com.maxkb4j.application.vo.PortalApplicationConversationVO;
import com.maxkb4j.application.vo.PortalApplicationVO;
import com.maxkb4j.application.vo.PortalConversationVO;

import java.util.List;

/**
 * 门户应用「对外」契约：门户可见应用、分类与历史会话查询。
 * <p>仅返回已发布且已上架门户（is_publish 且 is_portal）并对当前对话用户授权的应用。</p>
 *
 * @author tarzan
 */
public interface IPortalApplicationApi {

    /**
     * 门户应用分类页签：首项为「全部」，其后为有应用的分类。
     *
     * @param userId       当前对话用户ID
     * @param authenticated 是否为登录态对话用户（匿名用户仅可见公开应用）
     */
    List<PortalApplicationCategoryVO> listCategories(String userId, boolean authenticated);

    /**
     * 分页查询门户应用。
     *
     * @param name       应用名称，模糊匹配，可为空
     * @param categoryId 门户分类ID，可为空
     */
    IPage<PortalApplicationVO> pageApplications(int currentPage, int pageSize, String name, String categoryId,
                                                String userId, boolean authenticated);

    /**
     * 分页查询门户历史会话（主表为应用，每条应用附带最近 5 条会话与总数）。
     */
    IPage<PortalApplicationConversationVO> pageHistoricalConversations(int currentPage, int pageSize, String name,
                                                                       String categoryId, String userId,
                                                                       boolean authenticated);

    /**
     * 分页查询指定应用下的历史会话（仅摘要，支持摘要模糊查询）。
     *
     * @throws com.maxkb4j.common.exception.ApiException 应用未授权时抛出
     */
    IPage<PortalConversationVO> pageConversations(String applicationId, int currentPage, int pageSize,
                                                  String chatAbstract, String userId, boolean authenticated);
}
