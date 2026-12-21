package com.maxkb4j.chat.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.dto.ApplicationApiKeyDTO;
import com.maxkb4j.application.dto.ApplicationSimple;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationApi;
import com.maxkb4j.application.service.IApplicationApiKeyApi;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatMcpServiceTest {

    private static final String SECRET_KEY = "maxKb4j-test-key";

    private IApplicationApiKeyApi apiKeyApi;
    private IApplicationApi applicationApi;
    private IApplicationChatApi chatApi;
    private ChatMcpService service;

    @BeforeEach
    void setUp() {
        apiKeyApi = mock(IApplicationApiKeyApi.class);
        applicationApi = mock(IApplicationApi.class);
        chatApi = mock(IApplicationChatApi.class);
        service = new ChatMcpService(apiKeyApi, applicationApi, chatApi);
        when(apiKeyApi.getBySecretKey(SECRET_KEY)).thenReturn(apiKey());
    }

    @Test
    void initializeNegotiatesProtocolVersion() {
        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","id":1,"method":"initialize",
                 "params":{"protocolVersion":"2025-06-18"}}
                """), null);

        assertEquals(200, result.status());
        JSONObject body = bodyOf(result);
        assertEquals("1", String.valueOf(body.get("id")));
        JSONObject resultBody = body.getJSONObject("result");
        assertEquals("2025-06-18", resultBody.getString("protocolVersion"));
        assertEquals("maxkb-mcp", resultBody.getJSONObject("serverInfo").getString("name"));
    }

    @Test
    void notificationReturns202WithoutBody() {
        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """), null);

        assertEquals(202, result.status());
        assertNull(result.body());
        verify(chatApi, never()).chatMessage(any(), any(), any());
    }

    @Test
    void toolsListExposesAgentTool() {
        ApplicationSimple app = new ApplicationSimple();
        app.setId("app-1");
        app.setName("Test Agent");
        app.setDesc("A test agent");
        when(applicationApi.getAppSimpleById("app-1")).thenReturn(app);

        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","id":2,"method":"tools/list"}
                """), null);

        assertEquals(200, result.status());
        JSONObject body = bodyOf(result);
        JSONObject tool = body.getJSONObject("result").getJSONArray("tools").getJSONObject(0);
        assertEquals("agent_app-1", tool.getString("name"));
        assertEquals("Test Agent A test agent", tool.getString("description"));
    }

    @Test
    void toolsCallUsesStableApiKeyUserId() {
        when(chatApi.chatOpen(eq("app-1"), eq(false), anyString())).thenReturn("chat-1");
        JSONArray messages = new JSONArray();
        messages.add(new JSONObject(Map.of("type", "TEXT", "content", "answer-text")));
        when(chatApi.chatMessage(any(ChatParams.class), any(ChatState.class), any()))
                .thenReturn(new ChatResponse(new JSONObject(), messages, new JSONArray()));

        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","id":3,"method":"tools/call",
                 "params":{"name":"agent_app-1","arguments":{"message":"hi"}}}
                """), null);

        assertEquals(200, result.status());
        ArgumentCaptor<ChatState> captor = ArgumentCaptor.forClass(ChatState.class);
        verify(chatApi).chatMessage(any(ChatParams.class), captor.capture(), any());
        assertEquals("api-key-1", captor.getValue().getChatUserId());
        assertEquals(ChatUserType.APPLICATION_API_KEY, captor.getValue().getChatUserType());
        assertEquals(ChatSource.API_CALL, captor.getValue().getSource());

        JSONObject body = bodyOf(result);
        JSONObject toolResult = body.getJSONObject("result");
        assertNotNull(toolResult);
        assertEquals("answer-text", toolResult.getJSONArray("content").getJSONObject(0).getString("text"));
        assertEquals("chat-1", toolResult.getJSONObject("structuredContent").getString("chat_id"));
    }

    @Test
    void applicationScopeMismatchReturnsError() {
        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","id":4,"method":"tools/list"}
                """), "app-other");

        assertEquals(403, result.status());
        assertEquals(-32601, bodyOf(result).getJSONObject("error").getIntValue("code"));
    }

    @Test
    void missingAuthReturns401WithBearerChallenge() {
        MockHttpServletRequest request = request("""
                {"jsonrpc":"2.0","id":5,"method":"ping"}
                """);
        request.removeHeader("Authorization");

        ChatMcpService.McpResult result = service.handle(request, null);

        assertEquals(401, result.status());
        assertEquals("Bearer", result.headers().getFirst("WWW-Authenticate"));
        assertEquals(-32001, bodyOf(result).getJSONObject("error").getIntValue("code"));
    }

    @Test
    void unknownMethodReturnsMethodNotFound() {
        ChatMcpService.McpResult result = service.handle(request("""
                {"jsonrpc":"2.0","id":6,"method":"unknown"}
                """), null);

        assertEquals(200, result.status());
        JSONObject error = bodyOf(result).getJSONObject("error");
        assertEquals(-32601, error.getIntValue("code"));
        assertNotNull(error.getString("message"));
    }

    @Test
    void invalidJsonReturnsParseError() {
        ChatMcpService.McpResult result = service.handle(request("{not-json"), null);

        assertEquals(400, result.status());
        assertEquals(-32700, bodyOf(result).getJSONObject("error").getIntValue("code"));
    }

    @SuppressWarnings("unchecked")
    private JSONObject bodyOf(ChatMcpService.McpResult result) {
        return new JSONObject((Map<String, Object>) result.body());
    }

    private ApplicationApiKeyDTO apiKey() {
        ApplicationApiKeyDTO key = new ApplicationApiKeyDTO();
        key.setId("api-key-1");
        key.setSecretKey(SECRET_KEY);
        key.setApplicationId("app-1");
        key.setIsActive(true);
        return key;
    }

    private MockHttpServletRequest request(String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/chat/api/v3/mcp");
        request.setContentType("application/json");
        request.addHeader("Authorization", "Bearer " + SECRET_KEY);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }
}
