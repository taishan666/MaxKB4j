package com.maxkb4j.start;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.model.DataSource;
import com.maxkb4j.workflow.model.IWorkflow;
import com.maxkb4j.workflow.model.KnowledgeParams;
import com.maxkb4j.workflow.model.WorkflowSpec;
import com.maxkb4j.workflow.service.IWorkFlowActuator;
import com.maxkb4j.workflow.service.KnowledgeWorkflowStateListener;
import com.maxkb4j.workflow.service.WorkflowFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

/**
 * 知识库工作流入口端到端验证。
 *
 * <p>知识库走的是与应用不同的入口：{@link WorkflowSpec#knowledge}、数据源节点起步、
 * 无内容块输出、状态经 {@link KnowledgeWorkflowStateListener} 回调。
 * 这里用最小图验证这条路径，不触碰数据库里的知识库数据。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
class KnowledgeWorkflowEndToEndTest {

    private static final String DATA_SOURCE_NODE_ID = "ds-local";
    private static final String ACTION_ID = "e2e-knowledge-action";

    @Autowired
    private WorkflowFactory workflowFactory;

    @Autowired
    private IWorkFlowActuator workFlowActuator;

    @MockitoBean
    private KnowledgeWorkflowStateListener stateListener;

    @Test
    void 知识库工作流从数据源节点起步并回调状态() {
        LogicFlow logicFlow = LogicFlow.newInstance(minimalKnowledgeWorkflow());

        DataSource dataSource = new DataSource();
        dataSource.setNodeId(DATA_SOURCE_NODE_ID);
        dataSource.setFileList(List.of());

        KnowledgeParams params = KnowledgeParams.builder()
                .actionId(ACTION_ID)
                .knowledgeId("e2e-knowledge")
                .dataSource(dataSource)
                .debug(true)
                .build();

        IWorkflow workflow = workflowFactory.create(WorkflowSpec.knowledge(logicFlow, params).build());
        workFlowActuator.execute(workflow);

        assertThat(workflow.getWorkflowMode().name()).isEqualTo("KNOWLEDGE");
        assertThat(workflow.output().runtimeDetails())
                .as("应产出节点运行时详情")
                .isNotEmpty();
        assertThat(workflow.output().runtimeDetails().keySet())
                .as("应从数据源节点起步")
                .contains(DATA_SOURCE_NODE_ID);

        verify(stateListener, atLeastOnce())
                .onStateChange(eq(ACTION_ID), any(), eq("STARTED"));
        verify(stateListener, atLeastOnce())
                .onStateChange(eq(ACTION_ID), any(), eq("SUCCESS"));
    }

    @Test
    void 未指定数据源节点时不执行任何节点() {
        LogicFlow logicFlow = LogicFlow.newInstance(minimalKnowledgeWorkflow());
        KnowledgeParams params = KnowledgeParams.builder()
                .actionId(ACTION_ID)
                .knowledgeId("e2e-knowledge")
                .debug(true)
                .build();

        IWorkflow workflow = workflowFactory.create(WorkflowSpec.knowledge(logicFlow, params).build());
        workFlowActuator.execute(workflow);

        assertThat(workflow.output().runtimeDetails())
                .as("没有数据源节点时应直接收敛，不执行任何节点")
                .isEmpty();
    }

    /**
     * 最小知识库工作流：本地数据源 → 变量赋值。
     */
    private JSONObject minimalKnowledgeWorkflow() {
        JSONArray nodes = new JSONArray();
        nodes.add(node(DATA_SOURCE_NODE_ID, "data-source-local-node", "本地数据源"));
        nodes.add(node("assign", "variable-assign-node", "变量赋值"));

        JSONArray edges = new JSONArray();
        edges.add(edge(DATA_SOURCE_NODE_ID, "assign", DATA_SOURCE_NODE_ID + "_right"));

        JSONObject flow = new JSONObject();
        flow.put("nodes", nodes);
        flow.put("edges", edges);
        return flow;
    }

    private JSONObject node(String id, String type, String name) {
        JSONObject properties = new JSONObject();
        properties.put("nodeName", name);
        properties.put("nodeData", new JSONObject());
        JSONObject node = new JSONObject();
        node.put("id", id);
        node.put("type", type);
        node.put("properties", properties);
        return node;
    }

    private JSONObject edge(String source, String target, String anchor) {
        JSONObject edge = new JSONObject();
        edge.put("id", source + "->" + target);
        edge.put("sourceNodeId", source);
        edge.put("targetNodeId", target);
        edge.put("sourceAnchorId", anchor);
        return edge;
    }
}
