package com.maxkb4j.knowledge.executor;

import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.core.support.RagContentInjector;
import com.maxkb4j.knowledge.dto.ParagraphQuery;
import com.maxkb4j.knowledge.service.IRetrieveApi;
import com.maxkb4j.knowledge.vo.ParagraphRagVO;
import com.maxkb4j.tool.executor.AbsToolExecutor;
import dev.langchain4j.agent.tool.ToolExecutionRequest;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class KnowledgeExecutor extends AbsToolExecutor {

    public final RagContentInjector contentInjector;
    private final String knowledgeId;
    private final KnowledgeSetting knowledgeSetting;
    private final IRetrieveApi retrieveApi;

    public KnowledgeExecutor(String knowledgeId, KnowledgeSetting knowledgeSetting, IRetrieveApi retrieveApi) {
        this.knowledgeId = knowledgeId;
        this.knowledgeSetting = knowledgeSetting;
        this.retrieveApi = retrieveApi;
        this.contentInjector = new RagContentInjector();

    }


    @Override
    public String execute(ToolExecutionRequest toolExecutionRequest, Object memoryId) {
        Map<String, Object> args = argumentsAsMap(toolExecutionRequest.arguments());
        @SuppressWarnings("unchecked")
        List<String> queries = (List<String>) args.getOrDefault("queries", List.of());
        // 并行检索每个 query
        List<CompletableFuture<List<ParagraphRagVO>>> futures = queries.stream()
                .map(queryText -> CompletableFuture.supplyAsync(() -> {
                            ParagraphQuery query = ParagraphQuery.builder()
                                    .queryText(queryText)
                                    .imageList(List.of())
                                    .searchMode(knowledgeSetting.getSearchMode())
                                    .similarity(knowledgeSetting.getSimilarity())
                                    .topNumber(knowledgeSetting.getTopN())
                                    .build();
                           return retrieveApi.search(List.of(knowledgeId),List.of(),query);
                        }))
                .toList();
        // 等待所有任务完成并合并结果
        Set<String> seenIds = new HashSet<>();
        List<ParagraphRagVO> paragraphList = futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .filter(p -> seenIds.add(p.getId()))
                .toList();
        int maxCharNumber = knowledgeSetting.getMaxParagraphCharNumber();
        return contentInjector.formatJson(paragraphList, maxCharNumber);
    }

}

