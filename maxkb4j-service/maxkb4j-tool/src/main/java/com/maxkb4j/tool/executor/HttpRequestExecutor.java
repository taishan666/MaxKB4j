package com.maxkb4j.tool.executor;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.tool.dto.ToolHttpRequest;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Getter
public class HttpRequestExecutor extends AbsToolExecutor {

    /** 与 langchain4j DefaultPromptTemplateFactory 的变量占位符规则保持一致 */
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{\\s*(.+?)\\s*\\}\\}");

    private final ToolHttpRequest data;
    private final Map<String, Object> initParams;

    public HttpRequestExecutor(String code, Map<String, Object> initParams) {
        ToolHttpRequest tempData = JSONObject.parseObject(code, ToolHttpRequest.class);
        List<KeyAndValue> headers = tempData.getHeaders();
        List<KeyAndValue> params = tempData.getParams();
        // 过滤 Headers，为 null 时初始化为空列表以避免后续遍历 NPE
        if (headers != null) {
            headers.removeIf(this::isEmptyKeyAndValue);
        } else {
            tempData.setHeaders(new ArrayList<>());
        }

        // 过滤 Params，为 null 时初始化为空列表以避免后续遍历 NPE
        if (params != null) {
            params.removeIf(this::isEmptyKeyAndValue);
        } else {
            tempData.setParams(new ArrayList<>());
        }
        this.data = tempData;
        this.initParams = initParams;
    }

    private boolean isEmptyKeyAndValue(KeyAndValue kav) {
        if (kav == null) return true; // 如果列表中包含 null 元素，也移除

        boolean isKeyEmpty = (kav.getKey() == null || kav.getKey().trim().isEmpty());
        boolean isValueEmpty = (kav.getValue() == null || kav.getValue().toString().trim().isEmpty());

        // 只有当 key 和 value 都为空时，才返回 true (表示需要被移除)
        return isKeyEmpty && isValueEmpty;
    }

    @Override
    public String execute(ToolExecutionRequest toolExecutionRequest, Object memoryId) {
        Map<String, Object> variables = argumentsAsMap(toolExecutionRequest.arguments());
        // try-with-resources 确保读取 body 后关闭响应，避免底层连接泄漏
        try (HttpResponse response = execute(variables)) {
            return response.body();
        }
    }

    public HttpResponse execute(Map<String, Object> inputParams) {
        // 不直接修改调用方传入的 map：合并到新 map，initParams 保持原有覆盖语义
        Map<String, Object> variables = new LinkedHashMap<>();
        if (inputParams != null) {
            variables.putAll(inputParams);
        }
        if (initParams != null) {
            variables.putAll(initParams);
        }
        HttpRequest request = HttpUtil.createRequest(data.getMethod(), data.getUrl());
        // 模板渲染结果只写入局部变量，严禁回写共享字段 data：
        // langchain4j 在一次 AiService 调用的 agentic 循环里复用同一 ToolExecutor 实例，
        // 若原地写回，占位符会被首次调用的值永久替换，第二次调用将携带首次调用的参数值，
        // 且凭据字段（username/password/token）被改写后无法还原
        for (KeyAndValue header : data.getHeaders()) {
            if (StringUtils.isNotBlank(header.getKey()) && Objects.nonNull(header.getValue())) {
                String key = renderPrompt(header.getKey(), variables);
                String value = renderPrompt(String.valueOf(header.getValue()), variables);
                request.header(key, value);
            }
        }
        if (StringUtils.isNotBlank(data.getBody())) {
            String body = renderPrompt(data.getBody(), variables);
            request.body(body);
        }
        for (KeyAndValue param : data.getParams()) {
            if (StringUtils.isNotBlank(param.getKey()) && Objects.nonNull(param.getValue())) {
                String key = renderPrompt(param.getKey(), variables);
                String value = renderPrompt(String.valueOf(param.getValue()), variables);
                request.form(key, value);
            }
        }
        if (StringUtils.isNotBlank(data.getAuthType())) {
            switch (data.getAuthType()) {
                case "basic":
                    request.basicAuth(renderPrompt(data.getUsername(), variables),
                            renderPrompt(data.getPassword(), variables));
                    break;
                case "bearer":
                    request.bearerAuth(renderPrompt(data.getToken(), variables));
                    break;
            }
        }
        Integer configuredTimeout = data.getTimeout();
        int timeoutSeconds = configuredTimeout == null ? 30 : configuredTimeout;
        // 用 long 计算避免 int 溢出（timeout 秒值来自用户工具配置，无上限校验）
        long timeoutMillis = timeoutSeconds * 1000L;
        request.timeout((int) Math.min(timeoutMillis, Integer.MAX_VALUE));
        // 响应所有权移交给调用方：消费完 body 后必须关闭（HttpResponse 为 Closeable）
        return request.execute();
    }

    private String renderPrompt(String prompt, Map<String, Object> variables) {
        if (StringUtils.isBlank(prompt)) {
            return "";
        }
        // 自行替换而非调用 PromptTemplate：后者对缺失变量、值为 null 的变量以及渲染结果为空串
        // （如 header 值为单个可选占位符）都会抛 IllegalArgumentException，导致可选参数未提供时整个工具调用失败
        Matcher matcher = VARIABLE_PATTERN.matcher(prompt);
        StringBuilder rendered = new StringBuilder(prompt.length());
        while (matcher.find()) {
            Object value = variables.get(matcher.group(1).trim());
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(value == null ? "" : value.toString()));
        }
        matcher.appendTail(rendered);
        return rendered.toString();
    }
}
