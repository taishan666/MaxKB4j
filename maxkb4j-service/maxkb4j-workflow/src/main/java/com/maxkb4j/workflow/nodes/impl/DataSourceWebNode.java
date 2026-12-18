package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.DataSourceField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.HttpField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.service.IDocumentWebService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.DataSource;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Web 数据源节点：抓取目标页面并解析成文档列表。
 */
public class DataSourceWebNode extends WorkflowNode {

    /** 执行参数中数据源的键。 */
    private static final String DATA_SOURCE_PARAM = ParamField.DATA_SOURCE;
    /** 选择器缺省值：抓取整个 body。 */
    private static final String DEFAULT_SELECTOR = HttpField.BODY;

    private final IDocumentWebService documentWebService;

    public DataSourceWebNode(LfNode definition, NodeScope scope, IDocumentWebService documentWebService) {
        super(definition, scope);
        this.documentWebService = documentWebService;
    }

    @Override
    protected void execute() {
        Object value = scope().parameter(DATA_SOURCE_PARAM);
        if (!(value instanceof DataSource dataSource) || dataSource.getSourceUrl() == null) {
            scope().write(NodeField.DOCUMENT_LIST, List.of());
            return;
        }

        String sourceUrl = dataSource.getSourceUrl();
        String selector = dataSource.getSelector() == null ? DEFAULT_SELECTOR : dataSource.getSelector();
        List<DocumentSimple> documents = documentWebService.getDocumentList(sourceUrl, selector, true);

        Map<String, Object> inputParams = new LinkedHashMap<>();
        inputParams.put(DataSourceField.SOURCE_URL, sourceUrl);
        inputParams.put(DataSourceField.SELECTOR, selector);
        detail().put(DataSourceField.INPUT_PARAMS, inputParams);
        detail().put(DataSourceField.OUTPUT_PARAMS, documents);

        scope().write(NodeField.DOCUMENT_LIST, documents);
    }
}
