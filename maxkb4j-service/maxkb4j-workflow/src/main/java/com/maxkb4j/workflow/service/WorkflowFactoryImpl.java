package com.maxkb4j.workflow.service;

import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.enums.WorkflowMode;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.execution.ExecutionCallback;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.model.DataSource;
import com.maxkb4j.workflow.model.IWorkflow;
import com.maxkb4j.workflow.model.KnowledgeParams;
import com.maxkb4j.workflow.model.WorkflowSpec;
import com.maxkb4j.workflow.registry.NodeRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 工作流工厂：按规格组装图、参数与执行器。
 */
@Slf4j
@Component
public class WorkflowFactoryImpl implements WorkflowFactory {

    /** 应用工作流的起始节点 id。 */
    private static final String START_NODE_ID = NodeType.START.getKey();

    private final NodeRegistry registry;

    public WorkflowFactoryImpl(NodeRegistry registry) {
        this.registry = registry;
    }

    @Override
    public IWorkflow create(WorkflowSpec spec) {
        WorkflowGraph graph = WorkflowGraph.of(spec.getLogicFlow());
        return switch (spec.getKind()) {
            case APPLICATION -> application(graph, spec);
            case KNOWLEDGE -> knowledge(graph, spec);
        };
    }

    private KernelWorkflow application(WorkflowGraph graph, WorkflowSpec spec) {
        ChatParams chatParams = spec.getChatParams();
        ChatState chatState = spec.getChatState();
        Map<String, Object> parameters = WorkflowParameters.forChat(chatParams, chatState);

        WorkflowContext context = WorkflowContext.root();
        if (spec.getContextSnapshot() != null) {
            // 断点续跑：恢复上一轮的变量与已结束节点表，上游输出与汇聚状态得以延续
            context.restore(spec.getContextSnapshot());
        }

        Execution execution = Execution.create(graph, context, registry,
                chatCallback(spec.getCallback(),chatState.getChatId(), chatParams.getChatRecordId()), parameters, spec.getPriorDetails());
        return new KernelWorkflow(WorkflowMode.APPLICATION, execution, List.of(startNodeId(chatParams)));
    }

    /**
     * 起始节点：前端回传了暂停位置就从该位置续跑，否则从开始节点起步。
     *
     * <p>位置 id 缺失时回退到开始节点——{@code List.of} 不接受 null 元素，
     * 直接透传会让整次执行在启动前就抛 NPE。</p>
     */
    private String startNodeId(ChatParams chatParams) {
        ContentPosition position = chatParams.getPosition();
        return position == null || position.getId() == null ? START_NODE_ID : position.getId();
    }

    private KernelWorkflow knowledge(WorkflowGraph graph, WorkflowSpec spec) {
        KnowledgeParams knowledgeParams = spec.getKnowledgeParams();
        Map<String, Object> parameters = WorkflowParameters.forKnowledge(knowledgeParams);

        Execution execution = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), parameters);
        return new KernelWorkflow(WorkflowMode.KNOWLEDGE, execution,
                dataSourceNodeIds(graph, knowledgeParams.getDataSource()));
    }

    /**
     * 知识库工作流从数据源节点起步，且只跑本次上传对应的那一个。
     */
    private List<String> dataSourceNodeIds(WorkflowGraph graph, DataSource dataSource) {
        String nodeId = dataSource == null ? null : dataSource.getNodeId();
        if (nodeId == null) {
            log.warn("知识库工作流未指定数据源节点，本次不执行任何节点");
            return List.of();
        }
        boolean isDataSourceNode = graph.nodes().stream()
                .filter(node -> node.getId().equals(nodeId))
                .map(LfNode::getType)
                .anyMatch(type -> type != null && type.startsWith(NodeType.DATA_SOURCE_PREFIX));
        return isDataSourceNode ? List.of(nodeId) : List.of();
    }

    private ExecutionCallback chatCallback(ResultCallback<ChatMessageVO> callback, String chatId, String chatRecordId) {
        if (callback == null) {
            return ExecutionCallback.noop();
        }
        return new ExecutionCallback() {
            @Override
            public void onNext(Execution execution, Content content) {
                callback.onEvent(ChatMessageAdapter.toMessage(
                        content, chatId, chatRecordId));
            }

            @Override
            public void onComplete(Execution execution, Throwable error) {
                // 结束事件由应用层在 execute 返回后统一发出，这里不重复回调
            }
        };
    }
}
