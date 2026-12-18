package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.service.IDocumentParseService;
import com.maxkb4j.oss.service.IOssService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档内容提取节点：把引用的文件逐个解析成文本。
 */
public class DocumentExtractNode extends WorkflowNode {

    /** 多个文档内容之间的分隔符。 */
    public static final String SPLITTER = "\n-----------------------------------\n";

    private final IDocumentParseService documentParseService;
    private final IOssService ossService;

    public DocumentExtractNode(LfNode definition, NodeScope scope,
                               IDocumentParseService documentParseService, IOssService ossService) {
        super(definition, scope);
        this.documentParseService = documentParseService;
        this.ossService = ossService;
    }

    @Override
    protected void execute() throws Exception {
        Params params = scope().params(Params.class);
        List<String> reference = params.getDocumentList();
        if (reference == null || reference.size() < 2) {
            throw new IllegalArgumentException("文档提取节点的 documentList 引用不完整");
        }

        List<String> contentList = new ArrayList<>();
        List<DocumentSimple> documents = new ArrayList<>();
        for (OssFile file : ossFiles(scope().resolve(reference))) {
            // 对象存储流占用连接与游标，必须显式关闭
            try (InputStream stream = ossService.getStream(file.getFileId())) {
                String text = documentParseService.extractText(file.getName(), stream);
                contentList.add(text);
                documents.add(new DocumentSimple(file.getName(), text, file.getFileId()));
            }
        }

        String content = String.join(SPLITTER, contentList);
        scope().write(NodeField.CONTENT, content);
        scope().write(NodeField.DOCUMENT_LIST, documents);

        detail().put(NodeField.CONTENT, content.split(SPLITTER));
        detail().put(NodeField.DOCUMENT_LIST, documents);
    }

    private List<OssFile> ossFiles(Object resolved) {
        if (!(resolved instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(OssFile.class::isInstance).map(OssFile.class::cast).toList();
    }

    /**
     * 文档内容提取节点参数。
     */
    @Data
    public static class Params {
        private List<String> documentList;
    }
}
