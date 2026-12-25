package com.maxkb4j.workflow.nodes.impl;

import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.dto.Split;
import com.maxkb4j.knowledge.service.IDocumentSplitApi;
import com.maxkb4j.workflow.consts.WorkflowConstants.KnowledgeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.ValueCoercion;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 文档分段节点：按策略把文档内容切成段落。
 */
public class DocumentSplitNode extends WorkflowNode {

    /** 问答对分段策略。 */
    private static final String STRATEGY_QA = "qa";

    private final IDocumentSplitApi documentSplitApi;

    public DocumentSplitNode(LfNode definition, NodeScope scope, IDocumentSplitApi documentSplitApi) {
        super(definition, scope);
        this.documentSplitApi = documentSplitApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        // 引用值可能来自恢复的上下文（JSONArray，元素 JSONObject），需安全重建
        List<DocumentSimple> documents = ValueCoercion.toList(
                scope().resolve(params.getDocumentList()), DocumentSimple.class);

        for (DocumentSimple document : documents) {
            if (STRATEGY_QA.equals(params.getSplitStrategy())) {
                document.setParagraphs(qaSplit(document.getContent()));
            } else {
                Split split=Split.builder()
                        .mode("smart")
                        .limit(params.getChunkSize())
                        .childLength(256)
                        .autoClean(params.getWithFilter())
                        .build();
                document.setParagraphs(documentSplitApi.split(document.getContent(),split));
            }
        }

        relateProblems(documents, params);

        detail().put(KnowledgeField.SPLIT_STRATEGY, params.getSplitStrategy());
        detail().put(KnowledgeField.CHUNK_SIZE, params.getChunkSize());
        detail().put(NodeField.DOCUMENT_LIST, documents);

        scope().write(NodeField.PARAGRAPH_LIST, documents);
    }

    /**
     * 按配置把段落标题、文档名补进段落的关联问题列表。
     */
    private void relateProblems(List<DocumentSimple> documents, Params params) {
        boolean titleRelates = Boolean.TRUE.equals(params.getParagraphTitleRelateProblem());
        boolean nameRelates = Boolean.TRUE.equals(params.getDocumentNameRelateProblem());
        if (!titleRelates && !nameRelates) {
            return;
        }
        for (DocumentSimple document : documents) {
            if (document.getParagraphs() == null) {
                continue;
            }
            for (ParagraphSimple paragraph : document.getParagraphs()) {
                List<String> problems = paragraph.getProblemList();
                if (problems == null) {
                    problems = new ArrayList<>();
                    paragraph.setProblemList(problems);
                }
                if (titleRelates && StringUtils.isNotBlank(paragraph.getTitle())) {
                    problems.add(paragraph.getTitle());
                }
                if (nameRelates && StringUtils.isNotBlank(document.getName())) {
                    problems.add(document.getName());
                }
            }
        }
    }

    /**
     * 问答对分段：解析 Markdown 表格，每行一条「标题 / 内容 / 问题」。
     */
    private List<ParagraphSimple> qaSplit(String content) {
        List<ParagraphSimple> paragraphs = new ArrayList<>();
        boolean dataStarted = false;
        for (String rawLine : (content == null ? "" : content).split("\n")) {
            String line = rawLine.trim();
            if (!line.startsWith("|") || !line.endsWith("|")) {
                continue;
            }
            // 表头之后才是数据行，用分隔行（含 ---）标志数据开始
            if (!dataStarted) {
                if (line.contains("---")) {
                    dataStarted = true;
                }
                continue;
            }

            String[] cells = Arrays.stream(line.substring(1, line.length() - 1).split("\\|"))
                    .map(String::trim)
                    .toArray(String[]::new);
            if (cells.length < 3) {
                continue;
            }

            List<String> questions = cells[2].isEmpty()
                    ? List.of()
                    : Arrays.stream(cells[2].split("<br>"))
                            .map(String::trim)
                            .filter(question -> !question.isEmpty())
                            .toList();

            paragraphs.add(ParagraphSimple.builder()
                    .title(cells[0].isEmpty() ? null : cells[0])
                    .content(cells[1])
                    .problemList(new ArrayList<>(questions))
                    .build());
        }
        return paragraphs;
    }

    /**
     * 文档分段节点参数。
     */
    @Data
    public static class Params {
        private List<String> documentList;
        private String splitStrategy;
        private String[] patterns;
        private Integer chunkSize;
        private Boolean paragraphTitleRelateProblem;
        private Boolean documentNameRelateProblem;
        private Boolean withFilter;
    }
}
