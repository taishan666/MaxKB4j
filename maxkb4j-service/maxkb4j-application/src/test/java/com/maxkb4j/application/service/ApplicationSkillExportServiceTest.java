package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.InvalidSkillBaseUrlException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ApplicationSkillExportServiceTest {

    @Test
    void getChatBaseUrl_validatesAndAppendsChatPath() {
        assertEquals("http://localhost:8080/chat", ApplicationSkillExportService.getChatBaseUrl("http://localhost:8080"));
        assertEquals("http://localhost:8080/chat", ApplicationSkillExportService.getChatBaseUrl("  http://localhost:8080///  "));
        assertEquals("https://maxkb.example.com/maxkb/chat", ApplicationSkillExportService.getChatBaseUrl("https://maxkb.example.com/maxkb/"));

        for (String invalid : new String[]{"", "   ", "http://host\nMAXKB_API_KEY=xxx", "ftp://host", "http://", "http://host/chat?a=1", "http://host/chat#x", "http://host:99999", "http://host:abc"}) {
            assertThrows(InvalidSkillBaseUrlException.class, () -> ApplicationSkillExportService.getChatBaseUrl(invalid), invalid);
        }
    }

    @Test
    void getSkillName_normalizesAndFallsBackToId() {
        assertEquals("demo-agent", ApplicationSkillExportService.getSkillName(app("Demo Agent")));
        assertEquals("application-abc12345", ApplicationSkillExportService.getSkillName(app("中文智能体")));
        assertEquals("application-abc12345", ApplicationSkillExportService.getSkillName(app("")));
        assertEquals("a".repeat(64), ApplicationSkillExportService.getSkillName(app("A".repeat(100))));
    }

    @Test
    void exportSkills_writesZipWithSkillMdScriptAndEnv() throws IOException {
        IApplicationService applicationService = mock(IApplicationService.class);
        ApplicationEntity application = app("Demo Agent");
        application.setDesc("Line1\nLine2: test");
        JSONObject field1 = new JSONObject();
        field1.put("field", "q");
        field1.put("label", "问题");
        field1.put("required", true);
        JSONObject field2 = new JSONObject();
        field2.put("field", "opt");
        field2.put("label", new JSONObject());
        field2.put("required", false);
        JSONArray fieldList = new JSONArray();
        fieldList.add(field1);
        fieldList.add(field2);
        JSONObject properties = new JSONObject();
        properties.put("user_input_field_list", fieldList);
        JSONObject baseNode = new JSONObject();
        baseNode.put("type", "base-node");
        baseNode.put("properties", properties);
        JSONArray nodes = new JSONArray();
        nodes.add(baseNode);
        JSONObject workFlow = new JSONObject();
        workFlow.put("nodes", nodes);
        application.setWorkFlow(workFlow);
        when(applicationService.getById(application.getId())).thenReturn(application);

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        new ApplicationSkillExportService(applicationService).exportSkills(application.getId(), null, request, response);

        assertEquals("application/zip", response.getContentType());
        assertEquals("attachment; filename=\"demo-agent.zip\"", response.getHeader("Content-Disposition"));

        Map<String, String> entries = readZip(response.getContentAsByteArray());
        assertEquals(3, entries.size());
        assertTrue(entries.containsKey("demo-agent/SKILL.md"));
        assertTrue(entries.containsKey("demo-agent/scripts/maxkb.py"));
        assertTrue(entries.get("demo-agent/scripts/maxkb.py").startsWith("#!/usr/bin/env python3"));
        assertEquals("MAXKB_BASE_URL=http://localhost/chat\n"
                + "MAXKB_APPLICATION_ID=abc12345-0000-0000-0000-000000000000\n"
                + "MAXKB_API_KEY=\n", entries.get("demo-agent/.env"));
        String skillMd = entries.get("demo-agent/SKILL.md");
        assertTrue(skillMd.startsWith("---\nname: demo-agent\n"));
        assertTrue(skillMd.contains("description: \"Line1 Line2: test Use this skill to ask the MaxKB application \\\"Demo Agent\\\".\""));
        assertTrue(skillMd.contains("- `q` (required): 问题"));
        assertTrue(skillMd.contains("- `opt` (optional)"));
    }

    @Test
    void exportSkills_missingApplicationThrows() {
        IApplicationService applicationService = mock(IApplicationService.class);
        assertThrows(ApiException.class, () -> new ApplicationSkillExportService(applicationService)
                .exportSkills("missing", "http://localhost", new MockHttpServletRequest(), new MockHttpServletResponse()));
    }

    private static ApplicationEntity app(String name) {
        ApplicationEntity application = new ApplicationEntity();
        application.setId("abc12345-0000-0000-0000-000000000000");
        application.setName(name);
        return application;
    }

    private static Map<String, String> readZip(byte[] bytes) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return entries;
    }
}
