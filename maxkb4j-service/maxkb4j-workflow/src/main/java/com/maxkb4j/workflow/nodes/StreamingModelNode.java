package com.maxkb4j.workflow.nodes;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.util.MimeTypeUtils;
import com.maxkb4j.common.util.StreamTextAccumulator;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.core.langchain4j.AiChatMemory;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.oss.service.IOssFileApi;
import com.maxkb4j.tool.service.IToolFormatterService;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.ReasoningContent;
import com.maxkb4j.workflow.message.TextContent;
import com.maxkb4j.workflow.message.ToolContent;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.tool.ToolProvider;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.springframework.web.util.UriUtils.extractFileExtension;

/**
 * 流式模型节点基类。
 *
 * <p>节点跑在虚拟线程上，因此流式消费可以同步阻塞等待，不必再把节点拆成异步处理器。
 * 流回调里统一用 {@link #isCancelled()} 短路：节点被取消后不再累积文本、不再推送内容块。</p>
 */
@Slf4j
public abstract class StreamingModelNode extends WorkflowNode {

    /** 全局作用域中会话 id 的键。 */
    private static final String CHAT_ID = ChatField.CHAT_ID;

    protected final IModelProviderApi modelProviderApi;
    protected final IToolFormatterService toolFormatterService;
    protected final IOssFileApi ossFileApi;

    protected StreamingModelNode(LfNode definition, NodeScope scope,
                                 IModelProviderApi modelProviderApi,
                                 IToolFormatterService toolFormatterService,
                                 IOssFileApi ossFileApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
        this.toolFormatterService = toolFormatterService;
        this.ossFileApi = ossFileApi;
    }

    // ==================== 模型与会话构建 ====================

    /**
     * 解析模型配置：{@code modelIdType} 为引用时从上下文取值，否则用节点自身配置。
     */
    protected ModelConfig resolveModelConfig(ModelAwareParams params) {
        return ModelConfigResolver.resolve(scope(), params);
    }

    /**
     * 构建流式 Assistant。
     */
    protected Assistant buildAssistant(ModelConfig modelConfig, String systemPrompt,
                                       List<ChatMessage> historyMessages, List<ToolProvider> toolProviders) {
        AiServices<Assistant> builder = AiServiceFactory.builder(Assistant.class);
        if (StringUtils.isNotBlank(systemPrompt)) {
            builder.systemMessage(systemPrompt);
        }
        if (historyMessages != null && !historyMessages.isEmpty()) {
            Object chatId = scope().readFrom(WorkflowContext.GLOBAL, CHAT_ID);
            builder.chatMemory(AiChatMemory.withMessages(
                    chatId == null ? null : chatId.toString(), historyMessages));
        }
        if (toolProviders != null && !toolProviders.isEmpty()) {
            builder.toolProviders(toolProviders);
        }
        StreamingChatModel chatModel = modelProviderApi.buildStreamingChatModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());
        return builder.streamingChatModel(chatModel).build();
    }

    /**
     * 按图片字段引用从对象存储加载图片，构建成多模态内容。
     * 加载失败只记日志并返回空列表，不中断节点。
     */
    protected List<Content> buildImageContents(List<String> imageFieldList) {
        List<Content> contents = new ArrayList<>();
        if (imageFieldList == null || imageFieldList.size() < 2) {
            return contents;
        }
        try {
            Object resolved = scope().resolve(imageFieldList);
            if (!(resolved instanceof List<?> files)) {
                return contents;
            }
            for (Object item : files) {
                if (!(item instanceof OssFile file)) {
                    continue;
                }
                byte[] bytes = ossFileApi.getBytes(file.getFileId());
                String base64 = Base64.getEncoder().encodeToString(bytes);
                String extension = extractFileExtension(file.getName());
                contents.add(ImageContent.from(base64, MimeTypeUtils.getMimeType(extension)));
            }
            onImageContentsBuilt(files);
        } catch (Exception e) {
            log.warn("节点 [{}] 加载图片内容失败", id(), e);
        }
        return contents;
    }

    /**
     * 图片内容构建完成后的钩子，子类可覆写以记录额外详情。
     */
    protected void onImageContentsBuilt(List<?> imageFiles) {
        // 默认空实现
    }

    /**
     * 解析模型设置里的推理内容开关。
     */
    protected boolean resolveReasoningContentEnable(JSONObject modelSetting) {
        return modelSetting != null && modelSetting.getBooleanValue(NodeField.REASONING_CONTENT_ENABLE);
    }

    // ==================== 流式消费 ====================

    /**
     * 消费 token 流并阻塞等待完成。
     *
     * @throws RuntimeException 流式调用失败时抛出，由节点模板方法转为异常收口
     */
    protected StreamOutcome consume(TokenStream tokenStream, StreamOptions options) {
        detail().put(NodeField.IS_RESULT, options.isResult());
        detail().put(NodeField.REASONING_CONTENT_ENABLE, options.reasoningContentEnable());

        StreamTextAccumulator answerText = new StreamTextAccumulator();
        StreamTextAccumulator reasoningText = new StreamTextAccumulator();
        CompletableFuture<TokenUsage> completion = new CompletableFuture<>();

        String thinkingId = IdWorker.get32UUID();
        String answerId = IdWorker.get32UUID();
        // 首个正文片段到达即代表思考结束，此时补发一条空内容的思考结束块
        AtomicBoolean thinkingEnded = new AtomicBoolean(false);
        AtomicReference<String> toolName = new AtomicReference<>("");

        tokenStream
                .onPartialThinking(thinking -> {
                    if (isCancelled()) {
                        return;
                    }
                    reasoningText.append(thinking.text());
                    if (options.isResult() && options.reasoningContentEnable()) {
                        emit(new ReasoningContent(thinkingId, thinking.text(),
                                NodeStatus.RUNNING, nodeInfo(), ContentPosition.of(id())));
                    }
                })
                .beforeToolExecution(toolExecute -> {
                    if (isCancelled()) {
                        return;
                    }
                    toolName.set(toolFormatterService.formatName(toolExecute.request()));
                    if (options.isResult() && options.toolOutputEnable()) {
                        emit(new ToolContent(toolExecute.request().id(), toolName.get(),
                                toolExecute.request().arguments(), "",
                                NodeStatus.RUNNING, nodeInfo(), ContentPosition.of(id())));
                    }
                })
                .onToolExecuted(toolExecute -> {
                    if (isCancelled()) {
                        return;
                    }
                    if (options.isResult() && options.toolOutputEnable()) {
                        emit(new ToolContent(toolExecute.request().id(), toolName.get(), "",
                                toolExecute.result(),
                                toolExecute.hasFailed() ? NodeStatus.FAIL : NodeStatus.SUCCESS,
                                nodeInfo(), ContentPosition.of(id())));
                    }
                })
                .onPartialResponse(content -> {
                    if (isCancelled()) {
                        return;
                    }
                    if (thinkingEnded.compareAndSet(false, true)
                            && options.isResult() && options.reasoningContentEnable()) {
                        emit(new ReasoningContent(thinkingId, "",
                                NodeStatus.SUCCESS, nodeInfo(), ContentPosition.of(id())));
                    }
                    answerText.append(content);
                    if (options.isResult()) {
                        emit(new TextContent(answerId, content,
                                NodeStatus.RUNNING, nodeInfo(), ContentPosition.of(id())));
                    }
                })
                .onCompleteResponse(response -> completion.complete(response.tokenUsage()))
                .onError(completion::completeExceptionally)
                .start();

        TokenUsage usage;
        try {
            usage = completion.join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw cause instanceof RuntimeException runtime ? runtime : new RuntimeException(cause);
        }

        return new StreamOutcome(answerText.toString(), reasoningText.toString(), usage);
    }

    /**
     * 把流式结果写进上下文与详情。
     */
    protected void writeOutcome(StreamOutcome outcome) {
        scope().write(NodeField.ANSWER, outcome.answer());
        scope().write(NodeField.REASONING_CONTENT_SNAKE, outcome.reasoningContent());
        scope().write(RuntimeDetailField.EXCEPTION_MESSAGE_SNAKE, "");
        detail().put(NodeField.ANSWER, outcome.answer());
        detail().put(NodeField.REASONING_CONTENT, outcome.reasoningContent());
        if (outcome.usage() != null) {
            recordUsage(outcome.usage().inputTokenCount(), outcome.usage().outputTokenCount());
            detail().put(NodeField.MESSAGE_TOKENS, outcome.usage().inputTokenCount());
            detail().put(NodeField.ANSWER_TOKENS, outcome.usage().outputTokenCount());
        }
    }

    /**
     * 流式输出开关。
     *
     * @param isResult               是否为结果节点（否则不向前端推送内容块）
     * @param reasoningContentEnable 是否推送推理内容
     * @param toolOutputEnable       是否推送工具调用消息
     */
    protected record StreamOptions(boolean isResult, boolean reasoningContentEnable, boolean toolOutputEnable) {

        public static StreamOptions withoutTools(boolean isResult, boolean reasoningContentEnable) {
            return new StreamOptions(isResult, reasoningContentEnable, false);
        }

        public static StreamOptions of(boolean isResult, boolean reasoningContentEnable, boolean toolOutputEnable) {
            return new StreamOptions(isResult, reasoningContentEnable, toolOutputEnable);
        }
    }

    /**
     * 流式消费结果。
     */
    protected record StreamOutcome(String answer, String reasoningContent, TokenUsage usage) {
    }
}
