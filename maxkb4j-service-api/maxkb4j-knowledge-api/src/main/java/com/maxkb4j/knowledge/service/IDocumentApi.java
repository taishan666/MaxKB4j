package com.maxkb4j.knowledge.service;

import com.maxkb4j.knowledge.dto.DocumentSplit;

import java.util.List;

public interface IDocumentApi {

    boolean batchCreateDocs(String knowledgeId, int knowledgeType, List<DocumentSplit> docs);

    boolean existsByKnowledgeIdAndId(String knowledgeId, String docId);
}
