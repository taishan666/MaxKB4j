package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.HttpField;

import cn.hutool.http.HttpResponse;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.tool.dto.ToolHttpRequest;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HTTP 请求节点。
 *
 * <p>写详情时把用户名、密码、令牌替换成掩码，避免凭据随节点详情一起持久化泄露。</p>
 */
public class HttpNode extends WorkflowNode {

    /** 凭据字段的掩码值。 */
    private static final String MASK = "******";

    private final IToolExecuteService toolExecuteService;

    public HttpNode(LfNode definition, NodeScope scope, IToolExecuteService toolExecuteService) {
        super(definition, scope);
        this.toolExecuteService = toolExecuteService;
    }

    @Override
    protected void execute() throws Exception {
        Params params = scope().params(Params.class);
        String requestJson = JSON.toJSONString(params);
        ToolHttpRequest request = JSONObject.parseObject(requestJson, ToolHttpRequest.class);

        try (HttpResponse response = toolExecuteService.httpExecute(
                requestJson, Map.of(), scope().promptVariables())) {
            int status = response.getStatus();
            String body = response.body();

            detail().putAll(safeDetails(request));
            scope().write(HttpField.STATUS, status);
            scope().write(HttpField.BODY, body);
        }
    }

    /**
     * 构造不含明文凭据的详情。
     */
    private Map<String, Object> safeDetails(ToolHttpRequest request) {
        ToolHttpRequest safe = new ToolHttpRequest();
        safe.setUrl(request.getUrl());
        safe.setMethod(request.getMethod());
        safe.setBody(request.getBody());
        safe.setHeaders(request.getHeaders());
        safe.setParams(request.getParams());
        safe.setTimeout(request.getTimeout());
        safe.setAuthType(request.getAuthType());
        safe.setUsername(request.getUsername() != null ? MASK : null);
        safe.setPassword(request.getPassword() != null ? MASK : null);
        safe.setToken(request.getToken() != null ? MASK : null);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put(HttpField.URL, request.getUrl());
        details.put(HttpField.METHOD, request.getMethod());
        details.put(HttpField.HEADERS, request.getHeaders());
        details.put(HttpField.REQUEST_BODY, safe);
        details.put(HttpField.PARAMS, request.getParams());
        details.put(HttpField.TIMEOUT, request.getTimeout());
        return details;
    }

    /**
     * HTTP 请求节点参数。
     */
    @Data
    public static class Params {
        private String url;
        private String method;
        private String body;
        private JSONArray headers;
        private JSONArray params;
        private Integer timeout;
        private String authType;
        private String username;
        private String password;
        private String token;
    }
}
