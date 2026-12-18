package com.maxkb4j.knowledge.service;

import com.maxkb4j.knowledge.dto.DocumentSimple;

import java.util.List;

public interface IDocumentApi {

    boolean batchCreateDocs(String knowledgeId, int knowledgeType, List<DocumentSimple> docs);

    boolean existsByKnowledgeIdAndId(String knowledgeId, String docId);
}
