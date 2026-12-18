package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ToolField;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;

/**
 * MCP 节点：调用 MCP 服务器上的工具。
 *
 * <p>工具参数里以数组形式给出的值视为引用，执行前替换成上游实际输出。</p>
 */
public class McpNode extends WorkflowNode {

    private final IToolExecuteService toolExecuteService;

    public McpNode(LfNode definition, NodeScope scope, IToolExecuteService toolExecuteService) {
        super(definition, scope);
        this.toolExecuteService = toolExecuteService;
    }

    @Override
    protected void execute() throws Exception {
        Params params = scope().params(Params.class);
        JSONObject execParams = resolveToolParams(params.getToolParams());

        String resultText = toolExecuteService.mcpToolExecute(
                params.getMcpServers(), params.getMcpTool(), execParams);

        detail().put(ToolField.TOOL_PARAMS, execParams);
        detail().put(ToolField.MCP_TOOL, params.getMcpTool());

        scope().write(NodeField.RESULT, List.of(resultText));
    }

    /**
     * 数组形式的参数值是引用路径，替换成上下文实际值。
     */
    @SuppressWarnings("unchecked")
    private JSONObject resolveToolParams(JSONObject toolParams) {
        JSONObject execParams = new JSONObject();
        if (toolParams == null) {
            return execParams;
        }
        for (String key : toolParams.keySet()) {
            Object value = toolParams.get(key);
            if (value instanceof List<?> list && list.size() >= 2) {
                value = scope().resolve((List<String>) list);
            }
            execParams.put(key, value);
        }
        return execParams;
    }

    /**
     * MCP 节点参数。
     */
    @Data
    public static class Params {
        private JSONArray mcpTools;
        private String mcpTool;
        private String mcpSource;
        private JSONObject toolParams;
        private String mcpServers;
        private String mcpToolId;
    }
}
