package com.maxkb4j.knowledge.service;

public interface IDocumentParseApi {
    String extractText(String fileName, byte[] bytes);
}
