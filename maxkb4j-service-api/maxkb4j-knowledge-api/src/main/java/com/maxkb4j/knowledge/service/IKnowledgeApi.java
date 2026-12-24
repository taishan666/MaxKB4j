package com.maxkb4j.knowledge.service;

import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.knowledge.dto.KnowledgeSimple;

import java.util.List;

public interface IKnowledgeApi {

    List<KnowledgeSimple> listSimpleKnowledgeByIds(List<String> knowledgeIds);

    default KnowledgeSimple getSimpleKnowledgeById(String knowledgeId) {
        List<KnowledgeSimple> list = listSimpleKnowledgeByIds(List.of(knowledgeId));
        return list.isEmpty() ? null : list.getFirst();
    }

    /**
     * 知识库外部检索服务是否已开启，供对外 MCP / 检索接口鉴权使用。
     *
     * @param knowledgeId 知识库ID
     * @return 已开启返回 true，知识库不存在或未开启返回 false
     */
    boolean isExternalServiceEnabled(String knowledgeId);

    List<String> filterKnowledgeIds(List<String> knowledgeIds, ChatUserType chatUserType, String userId);
}
