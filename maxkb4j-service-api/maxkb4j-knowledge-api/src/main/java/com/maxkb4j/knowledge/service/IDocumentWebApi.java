package com.maxkb4j.knowledge.service;

import com.maxkb4j.knowledge.dto.DocumentSplit;

import java.util.List;

public interface IDocumentWebApi {
    List<DocumentSplit> getDocumentList(String sourceUrl, String selector, boolean isRecursive);

    List<DocumentSplit> getWebDocuments(String sourceUrl, String selector, boolean isRecursive);
}
