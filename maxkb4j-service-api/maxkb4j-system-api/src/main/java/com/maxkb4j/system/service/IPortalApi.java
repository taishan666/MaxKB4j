package com.maxkb4j.system.service;

import com.maxkb4j.system.dto.PortalProfile;

import java.util.List;

public interface IPortalApi {

    /**
     * 门户认证信息。
     *
     * @return 门户未初始化时返回默认配置；门户未开启公开访问时返回 {@code null}
     */
    PortalProfile profile();

    /**
     * 门户「智能体后端 API 访问」开关，对应 MaxKB 的 {@code get_portal_setting("enable_api")}。
     * <p>门户未初始化或未配置该字段时默认开启。</p>
     *
     * @return 是否开启 API 服务
     */
    boolean isEnableApi();

    /**
     * 门户「智能体 MCP 服务」开关，对应 portal 表的 {@code enable_agent_mcp_service}。
     * <p>门户未初始化或未配置该字段时默认关闭，仅显式开启时放行应用 MCP 接口。</p>
     *
     * @return 是否开启智能体 MCP 服务
     */
    boolean isEnableAgentMcpService();

    /**
     * 门户「知识库 API」开关，对应 portal 表的 {@code enable_knowledge_base_api}。
     * <p>门户未初始化或未配置该字段时默认关闭，仅显式开启时放行知识库 MCP 接口。</p>
     *
     * @return 是否开启知识库 API
     */
    boolean isEnableKnowledgeBaseApi();

    /**
     * 门户跨域白名单，对应 portal 表的 {@code enable_cors} 与 {@code cross_domain_list}。
     * <p>门户未初始化或未开启跨域时返回 {@code null}，调用方不做校验；
     * 已开启但未配置白名单时返回空列表，调用方应拒绝所有带 Origin 的请求。</p>
     *
     * @return 允许的来源列表，未开启跨域时为 {@code null}
     */
    List<String> getCorsAllowedOrigins();
}
