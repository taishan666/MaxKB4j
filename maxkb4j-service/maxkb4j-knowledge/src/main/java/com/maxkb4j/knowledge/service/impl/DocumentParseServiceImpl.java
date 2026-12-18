package com.maxkb4j.knowledge.service.impl;

import com.maxkb4j.knowledge.engine.impl.LocalParseEngine;
import com.maxkb4j.knowledge.service.IDocumentParseApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentParseServiceImpl implements IDocumentParseApi {

    private final LocalParseEngine localEngine;

    @Override
    public String extractText(String fileName, InputStream inputStream) {
        return localEngine.extractText(fileName, inputStream);
    }
}
