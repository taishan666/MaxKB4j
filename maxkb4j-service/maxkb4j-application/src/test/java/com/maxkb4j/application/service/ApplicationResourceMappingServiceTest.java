package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.common.constant.ResourceType;
import com.maxkb4j.system.dto.TargetResource;
import com.maxkb4j.system.service.IResourceMappingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ApplicationResourceMappingServiceTest {

    private static final String APP_ID = "app-1";

    @Mock
    private IResourceMappingService resourceMappingService;

    @Captor
    private ArgumentCaptor<List<TargetResource>> targetsCaptor;

    private ApplicationResourceMappingService mappingService() {
        return new ApplicationResourceMappingService(resourceMappingService);
    }

    private ApplicationEntity appWithNodeResources() {
        ApplicationEntity app = new ApplicationEntity();
        app.setId(APP_ID);
        app.setModelId("model-1");
        app.setApplicationIds(new ArrayList<>(List.of("app-ref")));
        app.setKnowledgeIds(new ArrayList<>(List.of("kb-ref")));
        app.setToolIds(new ArrayList<>(List.of("tool-ref")));

        JSONObject nodeData = new JSONObject();
        nodeData.put("applicationIds", JSONArray.parseArray("[\"node-app\"]"));
        nodeData.put("knowledgeIds", JSONArray.parseArray("[\"node-kb\"]"));
        nodeData.put("toolIds", JSONArray.parseArray("[\"node-tool\"]"));
        nodeData.put("toolLibId", "node-tool-lib");
        nodeData.put("modelId", "node-model");

        JSONObject properties = new JSONObject();
        properties.put("nodeData", nodeData);
        JSONObject node = new JSONObject();
        node.put("properties", properties);

        JSONArray nodes = new JSONArray();
        nodes.add(node);
        JSONObject workFlow = new JSONObject();
        workFlow.put("nodes", nodes);
        app.setWorkFlow(workFlow);
        return app;
    }

    @Test
    void saveResourceMappingsDoesNotMutateEntityCollections() {
        ApplicationEntity app = appWithNodeResources();
        ApplicationResourceMappingService service = mappingService();

        service.saveResourceMappings(app);
        service.saveResourceMappings(app);

        assertEquals(List.of("app-ref"), app.getApplicationIds());
        assertEquals(List.of("kb-ref"), app.getKnowledgeIds());
        assertEquals(List.of("tool-ref"), app.getToolIds());
    }

    @Test
    void repeatedSavesCollectSameTargetsWithoutAccumulation() {
        ApplicationEntity app = appWithNodeResources();
        ApplicationResourceMappingService service = mappingService();

        service.saveResourceMappings(app);
        service.saveResourceMappings(app);

        verify(resourceMappingService, times(2))
                .relation(eq(ResourceType.APPLICATION), eq(APP_ID), targetsCaptor.capture());

        List<List<TargetResource>> invocations = targetsCaptor.getAllValues();
        assertEquals(toTargetKeys(invocations.get(0)), toTargetKeys(invocations.get(1)));
        assertEquals(Set.of(
                "APPLICATION:app-ref", "APPLICATION:node-app",
                "KNOWLEDGE:kb-ref", "KNOWLEDGE:node-kb",
                "TOOL:tool-ref", "TOOL:node-tool", "TOOL:node-tool-lib",
                "MODEL:model-1", "MODEL:node-model"), toTargetKeys(invocations.get(1)));
    }

    private Set<String> toTargetKeys(List<TargetResource> targets) {
        return targets.stream()
                .map(target -> target.getTargetType() + ":" + target.getTargetId())
                .collect(Collectors.toSet());
    }
}
