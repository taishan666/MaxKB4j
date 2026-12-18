package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.MetadataField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.ValueCoercion;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.scoring.ScoringModel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 多路召回节点：把多路检索结果交给重排序模型打分，按阈值与 topN 过滤排序。
 *
 * <p>问题为空或没有任何可用段落时跳过打分直接返回空结果，
 * 避免打分模型对空输入抛出与真实原因无关的异常。</p>
 */
@Slf4j
public class RerankerNode extends WorkflowNode {

    /** 引用上限缺省值，与前端应用默认配置保持一致。 */
    private static final int DEFAULT_MAX_PARAGRAPH_CHAR_NUMBER = 5000;

    private final IModelProviderApi modelProviderApi;

    public RerankerNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        Object rawQuestion = scope().resolve(params.getQuestionReferenceAddress());
        String question = rawQuestion == null ? null : rawQuestion.toString();
        RerankerSetting setting = params.getRerankerSetting();

        List<RerankResult> documentList = new ArrayList<>();
        List<RerankResult> resultList = new ArrayList<>();

        List<List<String>> referenceList = params.getRerankerReferenceList();
        if (referenceList != null && !referenceList.isEmpty() && setting != null) {
            List<TextSegment> segments = collectSegments(referenceList);
            if (question == null || question.isBlank() || segments.isEmpty()) {
                log.warn("节点 [{}] 跳过重排序打分：问题为空={}，可用段落数={}",
                        id(), question == null || question.isBlank(), segments.size());
                writeResults(question, documentList, resultList, "", setting);
                return;
            }

            ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
            ScoringModel scoringModel = modelProviderApi.buildScoringModel(modelConfig.getModelId());
            Response<List<Double>> response = scoringModel.scoreAll(segments, question);
            List<Double> scores = response.content();
            if (scores == null || scores.isEmpty()) {
                log.warn("节点 [{}] 重排序模型未返回分数", id());
                writeResults(question, documentList, resultList, "", setting);
                return;
            }

            documentList = score(segments, scores);
            resultList = filterAndSort(documentList, setting);
        }

        String result = joinContent(resultList, setting);
        writeResults(question, documentList, resultList, result, setting);
    }

    /**
     * 把各路引用里的段落收集成可打分的文本段。
     */
    private List<TextSegment> collectSegments(List<List<String>> referenceList) {
        List<TextSegment> segments = new ArrayList<>();
        for (List<String> reference : referenceList) {
            // 引用值可能来自恢复的上下文（JSONArray/JSONObject）或为 null，需安全重建
            List<ParagraphRagVO> paragraphs = ValueCoercion.toList(scope().resolve(reference), ParagraphRagVO.class);
            for (ParagraphRagVO paragraph : paragraphs) {
                if (paragraph == null || paragraph.getContent() == null || paragraph.getContent().isBlank()) {
                    continue;
                }
                Map<String, Object> metadata = new HashMap<>();
                metadata.put(MetadataField.TITLE, nullToEmpty(paragraph.getTitle()));
                metadata.put(MetadataField.SIMILARITY, paragraph.getSimilarity() == null ? 0D : paragraph.getSimilarity());
                metadata.put(MetadataField.KNOWLEDGE_TYPE, nullToEmpty(paragraph.getKnowledgeType()));
                metadata.put(MetadataField.KNOWLEDGE_NAME, nullToEmpty(paragraph.getKnowledgeName()));
                metadata.put(MetadataField.DOCUMENT_NAME, nullToEmpty(paragraph.getDocumentName()));
                metadata.put(MetadataField.IS_ACTIVE, String.valueOf(paragraph.getIsActive() != null && paragraph.getIsActive()));
                segments.add(TextSegment.from(paragraph.getContent(), Metadata.from(metadata)));
            }
        }
        return segments;
    }

    private List<RerankResult> score(List<TextSegment> segments, List<Double> scores) {
        List<RerankResult> results = new ArrayList<>();
        for (int i = 0; i < segments.size() && i < scores.size(); i++) {
            TextSegment segment = segments.get(i);
            Map<String, Object> metadata = segment.metadata().toMap();
            metadata.put(NodeField.RELEVANCE_SCORE, scores.get(i));
            results.add(new RerankResult(segment.text(), metadata));
        }
        return results;
    }

    /**
     * 按相似度阈值过滤、按分数降序排序，再截取 topN。
     */
    private List<RerankResult> filterAndSort(List<RerankResult> documentList, RerankerSetting setting) {
        double similarity = setting.getSimilarity() == null ? 0 : setting.getSimilarity();
        List<RerankResult> filtered = documentList.stream()
                .filter(result -> {
                    Object score = result.getMetadata().get(NodeField.RELEVANCE_SCORE);
                    return score instanceof Double value && value > similarity;
                })
                .sorted((left, right) -> Double.compare(
                        (Double) right.getMetadata().get(NodeField.RELEVANCE_SCORE),
                        (Double) left.getMetadata().get(NodeField.RELEVANCE_SCORE)))
                .toList();

        Integer topN = setting.getTopN();
        int end = topN == null ? filtered.size() : Math.min(topN, filtered.size());
        return new ArrayList<>(filtered.subList(0, end));
    }

    private String joinContent(List<RerankResult> resultList, RerankerSetting setting) {
        String joined = String.join("", resultList.stream().map(RerankResult::getPageContent).toList());
        int max = setting != null && setting.getMaxParagraphCharNumber() != null
                ? setting.getMaxParagraphCharNumber()
                : DEFAULT_MAX_PARAGRAPH_CHAR_NUMBER;
        return joined.substring(0, Math.min(joined.length(), max));
    }

    private void writeResults(String question, List<RerankResult> documentList,
                              List<RerankResult> resultList, String result, RerankerSetting setting) {
        detail().put(NodeField.QUESTION, question == null ? "" : question);
        detail().put(NodeField.DOCUMENT_LIST, documentList);
        scope().write(NodeField.RESULT_LIST, resultList);
        scope().write(NodeField.RESULT, result);
    }

    private static String nullToEmpty(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 多路召回节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private RerankerSetting rerankerSetting;
        private List<String> questionReferenceAddress;
        private String rerankerModelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private List<List<String>> rerankerReferenceList;
        private Boolean showKnowledge;

        @Override
        public String getModelId() {
            return rerankerModelId;
        }

        @Override
        public JSONObject getModelParamsSetting() {
            return null;
        }
    }

    /**
     * 重排序配置。
     */
    @Data
    public static class RerankerSetting {
        private Integer topN;
        private Float similarity;
        private Integer maxParagraphCharNumber;
    }

    /**
     * 一条重排序结果。
     */
    @AllArgsConstructor
    @NoArgsConstructor
    @Data
    public static class RerankResult {
        private String pageContent;
        private Map<String, Object> metadata;
    }
}
