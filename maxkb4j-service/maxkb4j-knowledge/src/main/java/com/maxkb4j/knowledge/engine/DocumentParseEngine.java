package com.maxkb4j.knowledge.engine;

public interface DocumentParseEngine {

    String getName();

    boolean support(String fileName);

    String extractText(String fileName, byte[] bytes);
}
