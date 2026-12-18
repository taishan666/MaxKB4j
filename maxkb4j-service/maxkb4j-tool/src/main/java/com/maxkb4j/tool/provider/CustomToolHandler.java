package com.maxkb4j.tool.provider;

import com.maxkb4j.oss.service.IOssFileApi;
import com.maxkb4j.tool.annotation.ToolHandlerType;
import com.maxkb4j.tool.consts.ToolConstants;
import com.maxkb4j.tool.entity.ToolEntity;
import com.maxkb4j.tool.executor.GroovyScriptExecutor;
import com.maxkb4j.tool.service.ToolSpecificationBuilder;
import dev.langchain4j.service.tool.ToolExecutor;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Handler for CUSTOM tools: each tool runs a Groovy script executor.
 */
@Component
@ToolHandlerType(ToolConstants.ToolType.CUSTOM)
public class CustomToolHandler extends ExecutorToolHandler {

    private final IOssFileApi ossFileApi;

    public CustomToolHandler(ToolSpecificationBuilder toolSpecificationBuilder, IOssFileApi ossFileApi) {
        super(toolSpecificationBuilder);
        this.ossFileApi = ossFileApi;
    }

    @Override
    protected ToolExecutor createExecutor(ToolEntity tool) {
        return new GroovyScriptExecutor(tool.getCode(), tool.getInitParams(), Map.of("ossFileApi", ossFileApi));
    }
}