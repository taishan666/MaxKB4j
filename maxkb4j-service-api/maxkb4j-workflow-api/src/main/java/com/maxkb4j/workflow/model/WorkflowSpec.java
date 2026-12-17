package com.maxkb4j.workflow.model;

import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.service.WorkflowFactory;
import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 工作流构建规格（不可变值对象）。
 *
 * <p>作为 {@link WorkflowFactory#create(WorkflowSpec)} 的统一入参。
 * 调用方通过类型化静态工厂（{@link #application}/{@link #knowledge}）获得预置了
 * 必填项的构建器，避免传入与类别无关的字段。</p>
 */
@Getter
public final class WorkflowSpec {

    private final Kind kind;
    private final LogicFlow logicFlow;
    private final ChatParams chatParams;
    private final ChatState chatState;
    private final ResultCallback<ChatMessageVO> callback;
    private final Map<String, Object> contextSnapshot;
    private final List<Map<String, Object>> priorDetails;
    private final KnowledgeParams knowledgeParams;

    private WorkflowSpec(Builder builder) {
        this.kind = builder.kind;
        this.logicFlow = builder.logicFlow;
        this.chatParams = builder.chatParams;
        this.chatState = builder.chatState;
        this.callback = builder.callback;
        this.contextSnapshot = builder.contextSnapshot;
        this.priorDetails = builder.priorDetails;
        this.knowledgeParams = builder.knowledgeParams;
    }

    /**
     * 应用（聊天）工作流规格。
     */
    public static Builder application(LogicFlow logicFlow) {
        return new Builder(Kind.APPLICATION, logicFlow);
    }

    /**
     * 知识库工作流规格。
     */
    public static Builder knowledge(LogicFlow logicFlow, KnowledgeParams knowledgeParams) {
        return new Builder(Kind.KNOWLEDGE, logicFlow).knowledgeParams(knowledgeParams);
    }

    /**
     * 工作流规格类别。
     */
    public enum Kind {
        APPLICATION, KNOWLEDGE
    }

    /**
     * 规格构建器：静态工厂已按类别预置必填项，build() 时做终态校验。
     */
    public static final class Builder {

        private final Kind kind;
        private final LogicFlow logicFlow;
        private ChatParams chatParams;
        private ChatState chatState;
        private ResultCallback<ChatMessageVO> callback;
        private Map<String, Object> contextSnapshot;
        private List<Map<String, Object>> priorDetails;
        private KnowledgeParams knowledgeParams;

        private Builder(Kind kind, LogicFlow logicFlow) {
            this.kind = Objects.requireNonNull(kind, "kind cannot be null");
            this.logicFlow = Objects.requireNonNull(logicFlow, "logicFlow cannot be null");
        }

        public Builder chatParams(ChatParams chatParams) {
            this.chatParams = chatParams;
            return this;
        }

        public Builder chatState(ChatState chatState) {
            this.chatState = chatState;
            return this;
        }

        public Builder callback(ResultCallback<ChatMessageVO> callback) {
            this.callback = callback;
            return this;
        }

        /**
         * 断点续跑时传入上一轮持久化的上下文快照，引擎据此恢复变量与汇聚状态。
         */
        public Builder contextSnapshot(Map<String, Object> contextSnapshot) {
            this.contextSnapshot = contextSnapshot;
            return this;
        }

        /**
         * 断点续跑时传入上一轮的节点详情，引擎据此保留暂停前已执行节点的详情。
         */
        public Builder priorDetails(List<Map<String, Object>> priorDetails) {
            this.priorDetails = priorDetails;
            return this;
        }

        private Builder knowledgeParams(KnowledgeParams knowledgeParams) {
            this.knowledgeParams = knowledgeParams;
            return this;
        }

        public WorkflowSpec build() {
            if (kind == Kind.KNOWLEDGE) {
                Objects.requireNonNull(knowledgeParams, "knowledgeParams is required for KNOWLEDGE workflow");
            }
            return new WorkflowSpec(this);
        }
    }
}
