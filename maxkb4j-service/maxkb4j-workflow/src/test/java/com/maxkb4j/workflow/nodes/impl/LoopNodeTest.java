package com.maxkb4j.workflow.nodes.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.execution.ExecutionCallback;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfEdge;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.registry.NodeFactory;
import com.maxkb4j.workflow.registry.NodeRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 循环节点回归测试：迭代次数、信号作用域、循环变量可见性。
 *
 * <p>重点验证循环体内的 BREAK 只结束循环体，不会掐断父工作流——
 * 旧实现里信号是工作流级全局字段，循环内跳出会让父工作流的后继节点全部不执行。</p>
 */
class LoopNodeTest {

    private final List<String> executed = new CopyOnWriteArrayList<>();
    private final List<Content> emitted = new CopyOnWriteArrayList<>();
    private NodeRegistry registry;

    @BeforeEach
    void setUp() {
        executed.clear();
        emitted.clear();
        registry = new NodeRegistry(List.of(
                NodeFactory.of(NodeType.START, StartNode::new),
                NodeFactory.of(NodeType.LOOP, (def, scope) -> new LoopNode(def, scope, registry)),
                NodeFactory.of(NodeType.LOOP_START, LoopStartNode::new),
                NodeFactory.of(NodeType.LOOP_BREAK, LoopBreakNode::new),
                NodeFactory.of(NodeType.LOOP_CONTINUE, LoopContinueNode::new),
                NodeFactory.of(NodeType.FORM, FormNode::new),
                NodeFactory.of(NodeType.USER_SELECT, (def, scope) -> new EchoNode(def, scope))
        ));
    }

    /** 记录自身 id 的普通节点。 */
    private class EchoNode extends WorkflowNode {
        EchoNode(LfNode definition, NodeScope scope) {
            super(definition, scope);
        }

        @Override
        protected void execute() {
            executed.add(id());
            scope().write("value", id());
        }
    }

    // ==================== 图构造 ====================

    private static LfNode node(String id, String type, String name) {
        LfNode node = new LfNode();
        node.setId(id);
        node.setType(type);
        JSONObject properties = new JSONObject();
        properties.put("nodeName", name);
        node.setProperties(properties);
        return node;
    }

    private static LfNode nodeWithData(String id, String type, String name, JSONObject nodeData) {
        LfNode node = node(id, type, name);
        node.getProperties().put("nodeData", nodeData);
        return node;
    }

    private static LfEdge edge(String source, String target, String anchor) {
        LfEdge edge = new LfEdge();
        edge.setId(source + "->" + target + "@" + anchor);
        edge.setSourceNodeId(source);
        edge.setTargetNodeId(target);
        edge.setSourceAnchorId(anchor);
        return edge;
    }

    /**
     * 循环体：loop-start-node → body → 终止节点（break 或 continue）。
     */
    private static JSONObject loopBody(String terminalId, String terminalType, JSONObject terminalData) {
        JSONArray nodes = new JSONArray();
        nodes.add(toJson(node("loop-start-node", NodeType.LOOP_START.getKey(), "循环开始")));
        nodes.add(toJson(node("body", NodeType.USER_SELECT.getKey(), "循环体")));
        nodes.add(toJson(nodeWithData(terminalId, terminalType, "终止", terminalData)));

        JSONArray edges = new JSONArray();
        edges.add(toJson(edge("loop-start-node", "body", "loop-start-node_right")));
        edges.add(toJson(edge("body", terminalId, "body_right")));

        JSONObject body = new JSONObject();
        body.put("nodes", nodes);
        body.put("edges", edges);
        return body;
    }

    private static JSONObject toJson(Object value) {
        return (JSONObject) com.alibaba.fastjson.JSON.toJSON(value);
    }

    /**
     * 条件：loop-start-node 的 index 满足给定比较。
     */
    private static JSONObject indexCondition(String compare, String value) {
        JSONObject condition = new JSONObject();
        condition.put("field", List.of("loop-start-node", "index"));
        condition.put("compare", compare);
        condition.put("value", value);

        JSONObject data = new JSONObject();
        data.put("condition", "and");
        data.put("conditionList", new JSONArray(List.of(condition)));
        return data;
    }

    private static JSONObject loopParams(String loopType, Integer number, JSONObject body) {
        JSONObject data = new JSONObject();
        data.put("loopType", loopType);
        data.put("number", number);
        data.put("loopBody", body);
        return data;
    }

    private Execution run(JSONObject loopData) {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("loop", NodeType.LOOP.getKey(), "循环", loopData),
                        node("after", NodeType.USER_SELECT.getKey(), "循环后")),
                List.of(edge("start-node", "loop", "start-node_right"),
                        edge("loop", "after", "loop_right")));

        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                new ExecutionCallback() {
                    @Override
                    public void onNext(Execution e, Content content) {
                        emitted.add(content);
                    }

                    @Override
                    public void onComplete(Execution e, Throwable error) {
                    }
                },
                Map.of());
        execution.run("start-node");
        execution.await(10, TimeUnit.SECONDS);
        return execution;
    }

    // ==================== 用例 ====================

    @Test
    void 按指定次数迭代且循环后节点继续执行() {
        Execution execution = run(loopParams("NUMBER", 3,
                loopBody("tail", NodeType.USER_SELECT.getKey(), new JSONObject())));

        assertThat(executed).filteredOn("body"::equals).hasSize(3);
        assertThat(executed).contains("after");
        assertThat(execution.context().read("loop", "index")).isEqualTo(2);
    }

    @Test
    void 循环体内跳出不影响父工作流后续节点() {
        // index >= 1 时跳出：第 0 轮正常，第 1 轮跳出
        Execution execution = run(loopParams("NUMBER", 5,
                loopBody("breaker", NodeType.LOOP_BREAK.getKey(), indexCondition("ge", "1"))));

        assertThat(executed).filteredOn("body"::equals).hasSize(2);
        // 关键：父工作流的后继节点仍然执行，旧实现会被全局信号掐断
        assertThat(executed).contains("after");
        assertThat(execution.signal()).isEqualTo(com.maxkb4j.workflow.signal.Signal.NONE);
    }

    @Test
    void 循环体内继续信号进入下一轮() {
        Execution execution = run(loopParams("NUMBER", 3,
                loopBody("skipper", NodeType.LOOP_CONTINUE.getKey(), indexCondition("ge", "0"))));

        assertThat(executed).filteredOn("body"::equals).hasSize(3);
        assertThat(executed).contains("after");
    }

    @Test
    void 循环变量在循环结束后可被下游引用() {
        JSONObject body = loopBody("tail", NodeType.USER_SELECT.getKey(), new JSONObject());
        Execution execution = run(loopParams("NUMBER", 2, body));

        // 循环体内写入的 loop 作用域变量被镜像到循环节点作用域
        assertThat(execution.context().resolve(List.of("loop", "index"))).isNotNull();
        assertThat(execution.context().resolve(List.of("loop", "item"))).isNotNull();
    }

    @Test
    void 零次循环时循环后节点仍执行() {
        Execution execution = run(loopParams("NUMBER", 0,
                loopBody("tail", NodeType.USER_SELECT.getKey(), new JSONObject())));

        assertThat(executed).filteredOn("body"::equals).isEmpty();
        assertThat(executed).contains("after");
    }

    @Test
    void 续跑时从暂停轮次继续且循环体从暂停节点起步() {
        JSONObject formData = new JSONObject();
        formData.put("formFieldList", new JSONArray());
        formData.put("formContentFormat", "请填写");

        JSONObject body = new JSONObject();
        body.put("nodes", new JSONArray(List.of(
                node("loop-start-node", NodeType.LOOP_START.getKey(), "循环开始"),
                nodeWithData("form", NodeType.FORM.getKey(), "表单", formData))));
        body.put("edges", new JSONArray(List.of(
                edge("loop-start-node", "form", "loop-start-node_right"))));

        JSONObject loopData = new JSONObject();
        loopData.put("loopType", "NUMBER");
        // 共 2 轮、从第 1 轮续跑：只覆盖暂停的那一轮，避免后续全新轮次再次命中未提交表单
        loopData.put("number", 2);
        loopData.put("loopBody", body);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("loop", NodeType.LOOP.getKey(), "循环", loopData)),
                List.of(edge("start-node", "loop", "start-node_right")));

        Map<String, Object> parameters = new java.util.LinkedHashMap<>();
        parameters.put("position", new ContentPosition("loop", 1, ContentPosition.of("form")));
        parameters.put("formData", Map.of("name", "张三"));
        parameters.put("chunk_id", "chunk-1");

        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                ExecutionCallback.noop(), parameters);
        execution.run("loop");
        execution.await(10, TimeUnit.SECONDS);

        assertThat(execution.signal())
                .as("表单已提交，循环不应再次挂起")
                .isEqualTo(com.maxkb4j.workflow.signal.Signal.NONE);

        Map<String, Object> loopDetail = execution.details().stream()
                .filter(detail -> "loop".equals(detail.get("nodeId")))
                .findFirst()
                .orElseThrow();
        @SuppressWarnings("unchecked")
        List<List<Map<String, Object>>> children =
                (List<List<Map<String, Object>>>) loopDetail.get("children");
        assertThat(children)
                .as("应只跑暂停的那一轮，而不是从第 0 轮重跑")
                .hasSize(1);
        assertThat(children.getFirst())
                .as("循环体应从暂停的表单节点起步")
                .anyMatch(detail -> "form".equals(detail.get("nodeId")));
    }

    @Test
    void 续跑时保留暂停前已完成的迭代详情() {
        JSONObject body = new JSONObject();
        body.put("nodes", new JSONArray(List.of(
                node("loop-start-node", NodeType.LOOP_START.getKey(), "循环开始"),
                node("body", NodeType.USER_SELECT.getKey(), "循环体"))));
        body.put("edges", new JSONArray(List.of(
                edge("loop-start-node", "body", "loop-start-node_right"))));

        JSONObject loopData = new JSONObject();
        loopData.put("loopType", "NUMBER");
        loopData.put("number", 3);
        loopData.put("loopBody", body);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("loop", NodeType.LOOP.getKey(), "循环", loopData)),
                List.of(edge("start-node", "loop", "start-node_right")));
        WorkflowGraph graph = WorkflowGraph.of(flow);

        // 第一轮：完整跑 3 轮
        Execution first = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of());
        first.run("start-node");
        first.await(10, TimeUnit.SECONDS);
        List<Map<String, Object>> prior = first.details();

        // 第二轮：从第 2 轮续跑，只跑 1 轮
        Map<String, Object> parameters = new java.util.LinkedHashMap<>();
        parameters.put("position", new ContentPosition("loop", 2, null));
        Execution second = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), parameters, prior);
        second.run("loop");
        second.await(10, TimeUnit.SECONDS);

        Map<String, Object> loopDetail = second.details().stream()
                .filter(detail -> "loop".equals(detail.get("nodeId")))
                .findFirst()
                .orElseThrow();
        @SuppressWarnings("unchecked")
        List<List<Map<String, Object>>> children =
                (List<List<Map<String, Object>>>) loopDetail.get("children");

        assertThat(children)
                .as("暂停前已完成的 2 轮 + 本轮重跑的 1 轮")
                .hasSize(3);
        assertThat(loopDetail.get("current_index")).isEqualTo(2);
    }

    @Test
    void 子执行产出的内容块位置带迭代下标() {
        // 循环体里的节点发进度块，被循环节点包上 (循环节点id, 下标)
        run(loopParams("NUMBER", 2,
                loopBody("tail", NodeType.USER_SELECT.getKey(), new JSONObject())));

        List<Content> bodyProgress = emitted.stream()
                .filter(content -> "body".equals(content.nodeInfo().id()))
                .toList();
        assertThat(bodyProgress).hasSize(2);
        assertThat(bodyProgress.get(0).position().getId()).isEqualTo("loop");
        assertThat(bodyProgress.get(0).position().getIndex()).isEqualTo(0);
        assertThat(bodyProgress.get(1).position().getIndex()).isEqualTo(1);
    }
}
