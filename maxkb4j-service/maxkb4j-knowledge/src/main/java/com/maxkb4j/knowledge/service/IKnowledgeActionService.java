package com.maxkb4j.knowledge.service;

import com.alibaba.fastjson.JSONArray;

/**
 * 知识库动作服务模块内基础契约。
 */
public interface IKnowledgeActionService {

    void updateState(String id, JSONArray details, String state);
}
