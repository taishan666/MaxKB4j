package com.maxkb4j.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 门户历史会话分页中的应用记录：应用信息 + 最近会话。
 *
 * @author tarzan
 */
@Data
public class PortalApplicationConversationVO {

    private String id;

    private String name;

    private String icon;

    /**
     * 该应用下当前用户最近的会话（最多 5 条）
     */
    private List<PortalConversationVO> conversations;

    /**
     * 该应用下当前用户的会话总数
     */
    private Integer count;
}
