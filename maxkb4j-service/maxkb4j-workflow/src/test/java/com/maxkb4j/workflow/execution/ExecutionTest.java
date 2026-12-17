package com.maxkb4j.workflow.execution;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfEdge;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.message.ContentType;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.nodes.impl.DirectReplyNode;
import com.maxkb4j.workflow.nodes.impl.FormNode;
import com.maxkb4j.workflow.nodes.impl.StartNode;
import com.maxkb4j.workflow.registry.NodeFactory;
import com.maxkb4j.workflow.registry.NodeRegistry;
import com.maxkb4j.workflow.signal.Signal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 新执行内核回归测试：锚点路由、分支、AND 汇聚、信号作用域、取消与引用解析。
 */
class ExecutionTest {

    /** 记录执行顺序的收集器。 */
    private final List<String> executed = new CopyOnWriteArrayList<>();
    private final List<Content> emitted = new CopyOnWriteArrayList<>();
    private final List<Throwable> errors = new CopyOnWriteArrayList<>();

    private NodeRegistry registry;

    @BeforeEach
    void setUp() {
        executed.clear();
        emitted.clear();
        errors.clear();
        registry = new NodeRegistry(List.of(
                NodeFactory.of(NodeType.START, StartNode::new),
                NodeFactory.of(NodeType.REPLY, DirectReplyNode::new),
                NodeFactory.of(NodeType.FORM, FormNode::new),
                NodeFactory.of(NodeType.LOOP_BREAK, (def, scope) -> new SignalNode(def, scope, Signal.BREAK)),
                NodeFactory.of(NodeType.LOOP_CONTINUE, (def, scope) -> new SignalNode(def, scope, Signal.CONTINUE)),
                NodeFactory.of(NodeType.USER_SELECT, (def, scope) -> new EchoNode(def, scope)),
                NodeFactory.of(NodeType.VARIABLE_ASSIGN, (def, scope) -> new FailingNode(def, scope))
        ));
    }

    // ==================== 测试节点 ====================

    /** 执行后带上指定信号收口。 */
    private class SignalNode extends WorkflowNode {
        private final Signal signal;

        SignalNode(LfNode definition, NodeScope scope, Signal signal) {
            super(definition, scope);
            this.signal = signal;
        }

        @Override
        protected void execute() {
            executed.add(id());
            complete(NodeStatus.SUCCESS, null, null, signal);
        }
    }

    /** 正常执行并记录自身 id。 */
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

    /** 执行时抛异常。 */
    private class FailingNode extends WorkflowNode {
        FailingNode(LfNode definition, NodeScope scope) {
            super(definition, scope);
        }

        @Override
        protected void execute() {
            executed.add(id());
            throw new IllegalStateException("boom");
        }
    }

    // ==================== 图构造 ====================

    private List<Content> textContents() {
        return emitted.stream().filter(content -> content.type() == ContentType.TEXT).toList();
    }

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

    private Execution run(LogicFlow flow, Map<String, Object> parameters) {
        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                new ExecutionCallback() {
                    @Override
                    public void onNext(Execution e, Content content) {
                        emitted.add(content);
                    }

                    @Override
                    public void onComplete(Execution e, Throwable error) {
                        if (error != null) {
                            errors.add(error);
                        }
                    }
                },
                parameters);
        execution.run("start-node");
        execution.await(10, TimeUnit.SECONDS);
        return execution;
    }

    // ==================== 用例 ====================

    @Test
    void 按成功锚点派发后继节点() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A")),
                List.of(edge("start-node", "a", "start-node_right")));

        Execution execution = run(flow, Map.of("question", "你好"));

        assertThat(executed).containsExactly("a");
        assertThat(execution.context().read("start-node", "question")).isEqualTo("你好");
        assertThat(execution.context().read("a", "value")).isEqualTo("a");
    }

    @Test
    void 未命中锚点的分支不执行() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("hit", NodeType.USER_SELECT.getKey(), "命中"),
                        node("miss", NodeType.USER_SELECT.getKey(), "未命中")),
                List.of(edge("start-node", "hit", "start-node_right"),
                        edge("start-node", "miss", "start-node_other_right")));

        run(flow, Map.of());

        assertThat(executed).containsExactly("hit");
    }

    @Test
    void 并行分支都会执行() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        node("b", NodeType.USER_SELECT.getKey(), "B")),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("start-node", "b", "start-node_right")));

        run(flow, Map.of());

        assertThat(executed).containsExactlyInAnyOrder("a", "b");
    }

    @Test
    void AND汇聚节点等所有上游结束且只派发一次() {
        LfNode join = node("join", NodeType.USER_SELECT.getKey(), "汇聚");
        join.getProperties().put("condition", "AND");

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        node("b", NodeType.USER_SELECT.getKey(), "B"),
                        join),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("start-node", "b", "start-node_right"),
                        edge("a", "join", "a_right"),
                        edge("b", "join", "b_right")));

        run(flow, Map.of());

        assertThat(executed).containsExactlyInAnyOrder("a", "b", "join");
        assertThat(executed).filteredOn("join"::equals).hasSize(1);
    }

    @Test
    void 显式指定的起始节点不受AND汇聚门禁限制() {
        LfNode join = node("join", NodeType.USER_SELECT.getKey(), "汇聚");
        join.getProperties().put("condition", "AND");

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        join),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("a", "join", "a_right")));

        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of());
        // 断点续跑：直接从汇聚节点起步，上游本轮并未执行过
        execution.run("join");
        execution.await(10, TimeUnit.SECONDS);

        assertThat(executed).containsExactly("join");
    }

    @Test
    void 恢复上下文快照后上游变量与汇聚状态可延续() {
        LfNode join = node("join", NodeType.USER_SELECT.getKey(), "汇聚");
        join.getProperties().put("condition", "AND");

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        node("b", NodeType.USER_SELECT.getKey(), "B"),
                        join),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("start-node", "b", "start-node_right"),
                        edge("a", "join", "a_right"),
                        edge("b", "join", "b_right")));
        WorkflowGraph graph = WorkflowGraph.of(flow);

        // 第一轮：完整跑一遍并取快照
        Execution first = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of());
        first.run("start-node");
        first.await(10, TimeUnit.SECONDS);
        Map<String, Object> snapshot = first.context().snapshot();

        executed.clear();
        // 第二轮：恢复快照后只从 b 续跑，a 本轮不会执行
        WorkflowContext restored = WorkflowContext.root();
        restored.restore(snapshot);
        Execution second = Execution.create(graph, restored, registry,
                ExecutionCallback.noop(), Map.of());
        second.run("b");
        second.await(10, TimeUnit.SECONDS);

        assertThat(restored.read("a", "value"))
                .as("上游节点输出变量应从快照恢复")
                .isEqualTo("a");
        assertThat(executed)
                .as("汇聚节点靠快照里的已结束记录放行，a 本轮并未执行")
                .contains("join");
    }

    @Test
    void 续跑时保留上一轮已执行节点的详情() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        node("b", NodeType.USER_SELECT.getKey(), "B")),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("a", "b", "a_right")));
        WorkflowGraph graph = WorkflowGraph.of(flow);

        Execution first = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of());
        first.run("start-node");
        first.await(10, TimeUnit.SECONDS);
        List<Map<String, Object>> prior = first.details();
        assertThat(prior).hasSize(3);

        executed.clear();
        // 第二轮只从 b 续跑，a 与 start-node 本轮不会执行
        Execution second = Execution.create(graph, WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of(), prior);
        second.run("b");
        second.await(10, TimeUnit.SECONDS);

        List<Map<String, Object>> merged = second.details();
        assertThat(merged)
                .as("上一轮已执行节点的详情不应丢失")
                .hasSize(3);
        assertThat(merged.stream().map(detail -> detail.get("nodeId")).toList())
                .containsExactly("start-node", "a", "b");
        assertThat(merged.stream().map(detail -> detail.get("index")).toList())
                .as("序号从起点节点位置接续，不回退也不重复")
                .containsExactly(0, 1, 2);
    }

    @Test
    void 信号中断后不再派发后继() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("breaker", NodeType.LOOP_BREAK.getKey(), "跳出"),
                        node("after", NodeType.USER_SELECT.getKey(), "后续")),
                List.of(edge("start-node", "breaker", "start-node_right"),
                        edge("breaker", "after", "breaker_right")));

        Execution execution = run(flow, Map.of());

        assertThat(executed).containsExactly("breaker");
        assertThat(execution.signal()).isEqualTo(Signal.BREAK);
    }

    @Test
    void 节点异常写入异常信息并上报() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("bad", NodeType.VARIABLE_ASSIGN.getKey(), "坏节点"),
                        node("after", NodeType.USER_SELECT.getKey(), "后续")),
                List.of(edge("start-node", "bad", "start-node_right"),
                        edge("bad", "after", "bad_right")));

        Execution execution = run(flow, Map.of());

        assertThat(executed).containsExactly("bad");
        assertThat(errors).hasSize(1);
        assertThat(execution.context().read("bad", "exception_message")).isEqualTo("boom");
    }

    @Test
    void 开启异常分支时走异常锚点且不上报错误() {
        LfNode bad = node("bad", NodeType.VARIABLE_ASSIGN.getKey(), "坏节点");
        bad.getProperties().put("enableException", true);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        bad,
                        node("handler", NodeType.USER_SELECT.getKey(), "异常处理")),
                List.of(edge("start-node", "bad", "start-node_right"),
                        edge("bad", "handler", "bad_exception_right")));

        run(flow, Map.of());

        assertThat(executed).containsExactly("bad", "handler");
        assertThat(errors).isEmpty();
    }

    @Test
    void 禁用节点不参与执行() {
        LfNode disabled = node("off", NodeType.USER_SELECT.getKey(), "禁用");
        disabled.getProperties().put("disabled", true);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"), disabled),
                List.of(edge("start-node", "off", "start-node_right")));

        run(flow, Map.of());

        assertThat(executed).isEmpty();
    }

    @Test
    void 起始节点被禁用时执行立即收敛而非等待超时() {
        LfNode disabledStart = node("start-node", NodeType.START.getKey(), "禁用开始");
        disabledStart.getProperties().put("disabled", true);
        LogicFlow flow = new LogicFlow(List.of(disabledStart), List.of());

        AtomicBoolean completed = new AtomicBoolean();
        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                new ExecutionCallback() {
                    @Override
                    public void onNext(Execution e, Content content) {
                    }

                    @Override
                    public void onComplete(Execution e, Throwable error) {
                        completed.set(true);
                    }
                },
                Map.of());
        execution.run("start-node");
        execution.await(2, TimeUnit.SECONDS);

        assertThat(completed).isTrue();
        assertThat(executed).isEmpty();
        assertThat(execution.error()).isNull();
    }

    @Test
    void 回复节点按引用取值并输出内容块() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("replyType", "referencing");
        nodeData.put("fields", List.of("start-node", "question"));
        nodeData.put("isResult", true);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("reply", NodeType.REPLY.getKey(), "回复", nodeData)),
                List.of(edge("start-node", "reply", "start-node_right")));

        run(flow, Map.of("question", "你好"));

        List<Content> texts = textContents();
        assertThat(texts).hasSize(1);
        assertThat(texts.getFirst().toMap()).containsEntry("content", "你好");
    }

    @Test
    void 回复节点按模板渲染变量() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("replyType", "custom");
        nodeData.put("content", "问题：{{开始.question}}");
        nodeData.put("isResult", true);

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("reply", NodeType.REPLY.getKey(), "回复", nodeData)),
                List.of(edge("start-node", "reply", "start-node_right")));

        run(flow, Map.of("question", "你好"));

        List<Content> texts = textContents();
        assertThat(texts).hasSize(1);
        assertThat(texts.getFirst().toMap()).containsEntry("content", "问题：你好");
    }

    @Test
    void 取消后停止派发后继() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A"),
                        node("b", NodeType.USER_SELECT.getKey(), "B")),
                List.of(edge("start-node", "a", "start-node_right"),
                        edge("a", "b", "a_right")));

        Execution execution = Execution.create(
                WorkflowGraph.of(flow), WorkflowContext.root(), registry,
                ExecutionCallback.noop(), Map.of());
        execution.cancel();
        execution.run("start-node");
        execution.await(10, TimeUnit.SECONDS);

        assertThat(executed).isEmpty();
        assertThat(execution.signal()).isEqualTo(Signal.CANCELLED);
    }

    @Test
    void 详情按派发顺序编号并携带节点标识() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("a", NodeType.USER_SELECT.getKey(), "A")),
                List.of(edge("start-node", "a", "start-node_right")));

        Execution execution = run(flow, Map.of());

        List<Map<String, Object>> details = execution.details();
        assertThat(details).hasSize(2);
        assertThat(details.get(0)).containsEntry("nodeId", "start-node")
                .containsEntry("name", "开始")
                .containsEntry("index", 0);
        assertThat(details.get(1)).containsEntry("nodeId", "a")
                .containsEntry("index", 1)
                .containsEntry("upNodeIdList", List.of("start-node"));
    }

    @Test
    void 表单未提交时以FORM信号挂起且不算节点结束() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray());
        nodeData.put("formContentFormat", "请填写：{{form}}");

        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData),
                        node("after", NodeType.USER_SELECT.getKey(), "后续")),
                List.of(edge("start-node", "form", "start-node_right"),
                        edge("form", "after", "form_right")));

        Execution execution = run(flow, Map.of());

        assertThat(executed).as("挂起后不再派发后继").isEmpty();
        assertThat(execution.signal()).isEqualTo(Signal.FORM);
        // 表单等待提交只是暂停，不算执行结束，AND 汇聚不能据此放行
        assertThat(execution.context().isFinished("form")).isFalse();
        assertThat(emitted).as("应输出表单内容块").isNotEmpty();
    }

    @Test
    void 上下文按路径解析多级引用() {
        WorkflowContext context = WorkflowContext.root();
        context.write("node-a", "payload", Map.of("nested", Map.of("leaf", 42)));

        assertThat(context.resolve(List.of("node-a", "payload", "nested", "leaf"))).isEqualTo(42);
        assertThat(context.resolve(List.of("node-a", "missing"))).isNull();
        assertThat(context.resolve(List.of("node-a", "payload", "leaf"))).isNull();
    }

    @Test
    void 子上下文可读父层变量且不复制() {
        WorkflowContext parent = WorkflowContext.root();
        parent.write("ancestor", "value", "from-parent");

        WorkflowContext child = new WorkflowContext(Set.of("own-node"), parent);
        child.write("own-node", "value", "from-child");

        assertThat(child.read("ancestor", "value")).isEqualTo("from-parent");
        assertThat(child.read("own-node", "value")).isEqualTo("from-child");

        // 子层写入不属于自己的 scope 时交给父层
        child.write("ancestor", "value", "overwritten");
        assertThat(parent.read("ancestor", "value")).isEqualTo("overwritten");
    }

    @Test
    void 快照可恢复已结束节点表() {
        WorkflowContext context = WorkflowContext.root();
        context.write("node-a", "value", 1);
        context.markFinished("node-a", NodeStatus.SUCCESS.name());

        Map<String, Object> snapshot = context.snapshot();

        WorkflowContext restored = WorkflowContext.root();
        restored.restore(snapshot);

        assertThat(restored.read("node-a", "value")).isEqualTo(1);
        assertThat(restored.isFinished("node-a")).isTrue();
    }

    @Test
    void 已结束节点表随节点重启清除() {
        WorkflowContext context = WorkflowContext.root();
        context.markFinished("node-a", NodeStatus.SUCCESS.name());
        assertThat(context.isFinished("node-a")).isTrue();

        context.markStarted("node-a");
        assertThat(context.isFinished("node-a")).isFalse();
    }

    @Test
    void 重复注册节点类型时抛错() {
        NodeFactory first = NodeFactory.of(NodeType.START, StartNode::new);
        NodeFactory second = NodeFactory.of(NodeType.START, StartNode::new);

        List<NodeFactory> factories = new ArrayList<>();
        factories.add(first);
        factories.add(second);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> new NodeRegistry(factories));
    }

    @Test
    void 未注册节点类型时执行以错误收敛而非挂起() {
        LogicFlow flow = new LogicFlow(
                List.of(node("start-node", NodeType.START.getKey(), "开始"),
                        node("x", NodeType.MCP.getKey(), "未注册")),
                List.of(edge("start-node", "x", "start-node_right")));

        Execution execution = run(flow, Map.of());

        assertThat(errors).hasSize(1);
        assertThat(errors.getFirst()).isInstanceOf(IllegalStateException.class);
        assertThat(errors.getFirst()).hasMessageContaining("节点类型未注册");
    }
}
