package com.maxkb4j.tool.executor;

import cn.hutool.http.HttpResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * HttpRequestExecutor 模板渲染测试：LLM 未提供的可选参数不能导致工具调用失败。
 */
class HttpRequestExecutorTest {

    private static final String IDLE_CONFIG = "{\"method\":\"GET\",\"url\":\"http://127.0.0.1:1/\"}";

    private HttpServer server;
    private final AtomicReference<String> lastRequestBody = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/echo", exchange -> {
            lastRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "ok".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private String renderPrompt(String prompt, Map<String, Object> variables) throws Exception {
        Method method = HttpRequestExecutor.class.getDeclaredMethod("renderPrompt", String.class, Map.class);
        method.setAccessible(true);
        return (String) method.invoke(new HttpRequestExecutor(IDLE_CONFIG, Map.of()), prompt, variables);
    }

    @Test
    void missingOptionalVariableIsRenderedAsEmptyString() throws Exception {
        String rendered = renderPrompt("{\"keyword\":\"{{keyword}}\",\"pageSize\":\"{{pageSize}}\"}",
                Map.of("keyword", "maxkb"));
        assertEquals("{\"keyword\":\"maxkb\",\"pageSize\":\"\"}", rendered);
    }

    @Test
    void nullValuedVariableIsRenderedAsEmptyString() throws Exception {
        Map<String, Object> variables = new HashMap<>();
        variables.put("keyword", "maxkb");
        variables.put("pageSize", null);
        String rendered = renderPrompt("{{keyword}}/{{ pageSize }}", variables);
        assertEquals("maxkb/", rendered);
    }

    @Test
    void providedVariablesAreSubstituted() throws Exception {
        String rendered = renderPrompt("{{keyword}}-{{pageSize}}", Map.of("keyword", "maxkb", "pageSize", 10));
        assertEquals("maxkb-10", rendered);
    }

    @Test
    void templateWithoutVariablesIsUnchanged() throws Exception {
        String rendered = renderPrompt("plain $text \\ with {braces}", Map.of());
        assertEquals("plain $text \\ with {braces}", rendered);
    }

    @Test
    void blankPromptReturnsEmptyString() throws Exception {
        assertEquals("", renderPrompt("   ", Map.of()));
        assertEquals("", renderPrompt(null, Map.of()));
    }

    @Test
    void callerVariablesAreNotMutated() throws Exception {
        Map<String, Object> variables = new HashMap<>();
        variables.put("keyword", "maxkb");
        renderPrompt("{{keyword}}{{pageSize}}", variables);
        assertFalse(variables.containsKey("pageSize"));
        assertEquals(1, variables.size());
    }

    @Test
    void executeSucceedsWhenOptionalVariableIsAbsent() {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/echo";
        String code = "{\"method\":\"POST\",\"url\":\"" + url + "\","
                + "\"body\":\"{\\\"keyword\\\":\\\"{{keyword}}\\\",\\\"pageSize\\\":\\\"{{pageSize}}\\\"}\","
                + "\"headers\":[{\"key\":\"X-Trace\",\"value\":\"{{traceId}}\"}],"
                + "\"authType\":\"bearer\",\"token\":\"{{token}}\"}";
        HttpRequestExecutor executor = new HttpRequestExecutor(code, Map.of("token", "secret-token"));

        String responseBody;
        try (HttpResponse response = executor.execute(Map.of("keyword", "maxkb"))) {
            responseBody = response.body();
        }

        assertEquals("ok", responseBody);
        assertEquals("{\"keyword\":\"maxkb\",\"pageSize\":\"\"}", lastRequestBody.get());
    }
}
