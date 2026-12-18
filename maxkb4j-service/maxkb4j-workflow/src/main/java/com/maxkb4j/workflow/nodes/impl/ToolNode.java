package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.VariableField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.tool.dto.ToolInputField;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义函数 / 工具库节点：执行脚本或 HTTP 工具。
 *
 * <p>输入字段里的引用在执行前必须替换成上游实际输出，
 * 否则脚本参数会拿到引用路径数组而不是真实值。</p>
 */
public class ToolNode extends WorkflowNode {

    /** 字段取值来源为引用变量。 */
    private static final String SOURCE_REFERENCE = VariableField.REFERENCE;

    private final IToolExecuteService toolExecuteService;

    public ToolNode(LfNode definition, NodeScope scope, IToolExecuteService toolExecuteService) {
        super(definition, scope);
        this.toolExecuteService = toolExecuteService;
    }

    @Override
    protected void execute() throws Exception {
        Params params = scope().params(Params.class);
        resolveReferenceFields(params.getInputFieldList());

        Map<String, Object> inputParams = toolExecuteService.convertParamType(params.getInputFieldList());
        Object result = toolExecuteService.httpOrCodeExecute(
                params.getToolType(), params.getCode(), params.getInitParams(), inputParams);

        detail().put(NodeField.PARAMS, inputParams);
        if (Boolean.TRUE.equals(params.getIsResult())) {
            detail().put(NodeField.ANSWER, result == null ? "" : result.toString());
        }

        if (result instanceof Map<?, ?> resultMap) {
            Map<String, Object> flattened = new LinkedHashMap<>();
            resultMap.forEach((key, value) -> flattened.put(String.valueOf(key), value));
            scope().writeAll(flattened);
        }
        scope().write(NodeField.RESULT, result);
    }

    /**
     * 把输入字段中的引用替换成上游实际输出；非引用值与非法引用保持原样。
     */
    private void resolveReferenceFields(List<ToolInputField> inputFieldList) {
        if (inputFieldList == null) {
            return;
        }
        for (ToolInputField field : inputFieldList) {
            boolean isReference = field.getValue() instanceof List<?>
                    || SOURCE_REFERENCE.equals(field.getSource());
            if (!isReference) {
                continue;
            }
            field.setValue(resolveFieldValue(field.getValue(), field.getSource()));
        }
    }

    /**
     * 引用来源取上下文值，其余按字面量返回。
     */
    private Object resolveFieldValue(Object value, String source) {
        if (!SOURCE_REFERENCE.equals(source) && !(value instanceof List<?>)) {
            return value;
        }
        if (value instanceof List<?> list && list.size() >= 2) {
            List<String> reference = list.stream().map(String::valueOf).toList();
            return scope().resolve(reference);
        }
        return value;
    }

    /**
     * 工具节点参数。
     */
    @Data
    public static class Params {
        private String toolLibId;
        private List<ToolInputField> inputFieldList;
        private String code;
        private Map<String, Object> initParams;
        private Boolean isResult;
        private String toolType;
    }
}
