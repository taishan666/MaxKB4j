package com.maxkb4j.knowledge.service;

import java.io.InputStream;

public interface IDocumentParseApi {
    String extractText(String fileName, InputStream inputStream);
}
