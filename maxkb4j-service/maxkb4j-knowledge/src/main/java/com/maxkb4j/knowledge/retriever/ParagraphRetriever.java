package com.maxkb4j.knowledge.retriever;

import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.knowledge.dto.ParagraphQuery;
import com.maxkb4j.knowledge.mapper.DocumentMapper;
import com.maxkb4j.knowledge.mapper.ParagraphMapper;
import com.maxkb4j.knowledge.mapper.ProblemMapper;
import com.maxkb4j.knowledge.service.IKnowledgeApi;
import com.maxkb4j.knowledge.service.IRetrieveApi;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
import com.maxkb4j.knowledge.vo.TextChunkVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ParagraphRetriever implements IRetrieveApi {

    /**
     * similarity/topNumber 未传时的兜底值，与前端 hit_test 默认配置保持一致。
     */
    private static final float DEFAULT_SIMILARITY = 0.5f;
    private static final int DEFAULT_TOP_NUMBER = 5;

    private final ParagraphMapper paragraphMapper;
    private final DocumentMapper documentMapper;
    private final ProblemMapper problemMapper;
    private final DataRetriever dataRetriever;
    private final IKnowledgeApi knowledgeApi;


    @Override
    public List<ParagraphRagVO> authSearch(ChatUserType chatUserType, String userId, List<String> knowledgeIds, List<String> excludeParagraphIds, ParagraphQuery query) {
        List<String> authKnowledgeIds= knowledgeApi.filterKnowledgeIds(knowledgeIds, chatUserType,userId);
        return search(authKnowledgeIds, excludeParagraphIds, query);
    }

    @Override
    public List<ParagraphRagVO> search(List<String> knowledgeIds,List<String> excludeParagraphIds, ParagraphQuery query) {
        if (CollectionUtils.isEmpty(knowledgeIds)||Objects.isNull(query)) {
            return Collections.emptyList();
        }
        if(Objects.isNull(query.getSimilarity())) {
            query.setSimilarity(DEFAULT_SIMILARITY);
        }
        if(Objects.isNull(query.getTopNumber())) {
            query.setTopNumber(DEFAULT_TOP_NUMBER);
        }
        List<TextChunkVO> chunks = dataRetriever.search(knowledgeIds, excludeParagraphIds, query);
        if (CollectionUtils.isEmpty(chunks)) {
            return Collections.emptyList();
        }
        List<String> paragraphIds = chunks.stream().map(TextChunkVO::getSourceId).toList();
        Map<String, ParagraphRagVO> paragraphMap = paragraphMapper.retrievalParagraph(paragraphIds).stream()
                .collect(Collectors.toMap(ParagraphRagVO::getId, Function.identity()));
        // 按检索结果的原始顺序回填得分并组装结果
        List<ParagraphRagVO> paragraphs = chunks.stream()
                .map(chunk -> {
                    ParagraphRagVO paragraph = paragraphMap.get(chunk.getSourceId());
                    if (paragraph == null) {
                        return null;
                    }
                    paragraph.setSimilarity(chunk.getScore());
                    if (paragraph.getDocumentName() == null) {
                        paragraph.setDocumentName("");
                    }
                    return paragraph;
                })
                .filter(Objects::nonNull)
                .toList();
        List<String> hitParagraphIds = paragraphs.stream()
                .map(ParagraphRagVO::getId)
                .distinct()
                .toList();
        if (!hitParagraphIds.isEmpty()) {
            paragraphMapper.updateHitInfoByIds(hitParagraphIds);
            problemMapper.updateHitInfoByParagraphIds(hitParagraphIds);
        }
        List<String> documentIds = paragraphs.stream()
                .map(ParagraphRagVO::getDocumentId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!documentIds.isEmpty()) {
            documentMapper.updateHitInfoByIds(documentIds);
        }
        return paragraphs;
    }

}
