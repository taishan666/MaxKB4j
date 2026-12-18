package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.DataSource;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;

/**
 * 本地数据源节点：把本次上传的文件列表交给下游处理。
 */
public class DataSourceLocalNode extends WorkflowNode {

    /** 执行参数中数据源的键。 */
    private static final String DATA_SOURCE_PARAM = ParamField.DATA_SOURCE;

    public DataSourceLocalNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        DataSource dataSource = dataSource();
        List<OssFile> fileList = dataSource == null || dataSource.getFileList() == null
                ? List.of()
                : dataSource.getFileList();
        scope().write(NodeField.FILE_LIST, fileList);
    }

    private DataSource dataSource() {
        Object value = scope().parameter(DATA_SOURCE_PARAM);
        return value instanceof DataSource dataSource ? dataSource : null;
    }

    /**
     * 本地数据源节点参数。
     */
    @Data
    public static class Params {
        private Integer fileSizeLimit;
        private Integer fileCountLimit;
        private List<String> fileTypeList;
    }
}
