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
import com.maxkb4j.workflow.message.ContentType;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.registry.NodeFactory;
import com.maxkb4j.workflow.registry.NodeRegistry;
import com.maxkb4j.workflow.signal.Signal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 表单节点回归测试：提交判定、引用表单配置、字段重置与显隐条件解析。
 */
class FormNodeTest {

    private final List<Content> emitted = new CopyOnWriteArrayList<>();
    private final List<Throwable> errors = new CopyOnWriteArrayList<>();
    private NodeRegistry registry;

    @BeforeEach
    void setUp() {
        emitted.clear();
        errors.clear();
        registry = new NodeRegistry(List.of(
                NodeFactory.of(NodeType.START, StartNode::new),
                NodeFactory.of(NodeType.FORM, FormNode::new),
                NodeFactory.of(NodeType.USER_SELECT, (def, scope) -> new SeedNode(def, scope))
        ));
    }

    /** 把节点配置里的 seed 写进自身上下文，供表单节点引用。 */
    private static class SeedNode extends WorkflowNode {
        SeedNode(LfNode definition, NodeScope scope) {
            super(definition, scope);
        }

        @Override
        protected void execute() {
            JSONObject seed = scope().nodeData().getJSONObject("seed");
            if (seed != null) {
                seed.forEach((key, value) -> scope().write(key, value));
            }
        }
    }

    // ==================== 图构造 ====================

    private static LfNode nodeWithData(String id, String type, String name, JSONObject nodeData) {
        LfNode node = new LfNode();
        node.setId(id);
        node.setType(type);
        JSONObject properties = new JSONObject();
        properties.put("nodeName", name);
        properties.put("nodeData", nodeData);
        node.setProperties(properties);
        return node;
    }

    private static LfNode seedNode(String id, String name, JSONObject seed, List<String> declaredFields) {
        JSONObject nodeData = new JSONObject();
        nodeData.put("seed", seed);
        LfNode node = nodeWithData(id, NodeType.USER_SELECT.getKey(), name, nodeData);
        JSONArray fields = new JSONArray();
        for (String field : declaredFields) {
            JSONObject item = new JSONObject();
            item.put("value", field);
            fields.add(item);
        }
        JSONObject config = new JSONObject();
        config.put("fields", fields);
        node.getProperties().put("config", config);
        return node;
    }

    private static LfEdge edge(String source, String target, String anchor) {
        LfEdge edge = new LfEdge();
        edge.setId(source + "->" + target);
        edge.setSourceNodeId(source);
        edge.setTargetNodeId(target);
        edge.setSourceAnchorId(anchor);
        return edge;
    }

    private Execution run(List<LfNode> nodes, List<LfEdge> edges, Map<String, Object> parameters) {
        Execution execution = Execution.create(
                WorkflowGraph.of(new LogicFlow(nodes, edges)), WorkflowContext.root(), registry,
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

    private static List<LfNode> chain(LfNode... extra) {
        List<LfNode> nodes = new java.util.ArrayList<>();
        nodes.add(nodeWithData("start-node", NodeType.START.getKey(), "开始", new JSONObject()));
        nodes.addAll(List.of(extra));
        return nodes;
    }

    private static List<LfEdge> chainEdges(String... targets) {
        List<LfEdge> edges = new java.util.ArrayList<>();
        String previous = "start-node";
        for (String target : targets) {
            edges.add(edge(previous, target, previous + "_right"));
            previous = target;
        }
        return edges;
    }

    private Content formContent() {
        return emitted.stream()
                .filter(content -> content.type() == ContentType.FORM)
                .findFirst()
                .orElseThrow(() -> new AssertionError("未输出表单内容块，节点错误: "
                        + errors.stream().map(Throwable::toString).toList()
                        + " 堆栈: " + stackOf(errors)));
    }

    // ==================== 用例 ====================

    @Test
    void 未提交时以FORM信号挂起并输出表单块() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray());
        nodeData.put("formContentFormat", "请填写");

        Execution execution = run(
                chain(nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("form"), Map.of());

        assertThat(execution.signal()).isEqualTo(Signal.FORM);
        assertThat(formContent().toMap()).containsEntry("isSubmit", false);
    }

    @Test
    void 位置指向本节点时视为提交并复用块id() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray());
        nodeData.put("formContentFormat", "请填写");

        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("position", ContentPosition.of("form"));
        parameters.put("formData", Map.of("name", "张三"));
        parameters.put("chunkId", "chunk-from-frontend");

        Execution execution = run(
                chain(nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("form"), parameters);

        assertThat(execution.signal()).isEqualTo(Signal.NONE);
        assertThat(formContent().id()).isEqualTo("chunk-from-frontend");
        assertThat(formContent().toMap()).containsEntry("isSubmit", true);
        // 提交数据写进上下文供下游引用
        assertThat(execution.context().read("form", "name")).isEqualTo("张三");
        assertThat(execution.context().read("form", "formData")).isEqualTo(Map.of("name", "张三"));
    }

    @Test
    void 首次执行时生成新的块id() {
        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray());
        nodeData.put("formContentFormat", "请填写");

        run(chain(nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("form"), Map.of());

        assertThat(formContent().id()).isNotBlank();
    }

    @Test
    void 引用变量作为表单配置() {
        JSONObject seed = new JSONObject();
        seed.put("fields", new JSONArray(List.of(Map.of("field", "name", "label", "姓名"))));

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldType", "referencing");
        nodeData.put("formFieldReference", List.of("seed", "fields"));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("fields")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        List<Map<String, Object>> fields = formFieldList();
        assertThat(fields).hasSize(1);
        assertThat(fields.getFirst()).containsEntry("field", "name");
    }

    @Test
    void 引用变量为JSON字符串时也能解析() {
        JSONObject seed = new JSONObject();
        seed.put("fields", "[{\"field\":\"age\",\"label\":\"年龄\"}]");

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldType", "referencing");
        nodeData.put("formFieldReference", List.of("seed", "fields"));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("fields")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        assertThat(formFieldList()).hasSize(1);
        assertThat(formFieldList().getFirst()).containsEntry("field", "age");
    }

    @Test
    void 选择器选项列表取引用并计算默认值() {
        JSONObject seed = new JSONObject();
        seed.put("options", new JSONArray(List.of(
                Map.of("label", "甲", "value", "a"),
                Map.of("label", "乙", "value", "b", "default", true))));

        JSONObject field = new JSONObject();
        field.put("field", "city");
        field.put("input_type", "SingleSelect");
        field.put("assignment_method", "ref_variables");
        field.put("option_list", List.of("seed", "options"));
        field.put("value_field", "value");

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray(List.of(field)));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("options")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        Map<String, Object> reset = formFieldList().getFirst();
        assertThat((List<?>) reset.get("option_list")).hasSize(2);
        // 只有乙标了 default，单选取其值
        assertThat(reset.get("default_value")).isEqualTo("b");
    }

    @Test
    void 多选类型默认值返回列表() {
        JSONObject seed = new JSONObject();
        seed.put("options", new JSONArray(List.of(
                Map.of("label", "甲", "value", "a", "default", true),
                Map.of("label", "乙", "value", "b", "default", true))));

        JSONObject field = new JSONObject();
        field.put("field", "tags");
        field.put("input_type", "MultiSelect");
        field.put("assignment_method", "ref_variables");
        field.put("option_list", List.of("seed", "options"));
        field.put("value_field", "value");

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray(List.of(field)));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("options")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        assertThat(formFieldList().getFirst().get("default_value")).isEqualTo(List.of("a", "b"));
    }

    @Test
    void JSON输入默认值取引用() {
        JSONObject seed = new JSONObject();
        seed.put("payload", Map.of("k", "v"));

        JSONObject field = new JSONObject();
        field.put("field", "body");
        field.put("input_type", "JsonInput");
        field.put("default_value_assignment_method", "ref_variables");
        field.put("default_value", List.of("seed", "payload"));

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray(List.of(field)));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("payload")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        assertThat(formFieldList().getFirst().get("default_value")).isEqualTo(Map.of("k", "v"));
    }

    @Test
    void 显隐条件左值取引用且模板值被渲染() {
        JSONObject seed = new JSONObject();
        seed.put("flag", true);
        seed.put("threshold", 5);

        JSONObject condition = new JSONObject();
        condition.put("field", List.of("seed", "flag"));
        condition.put("value", "{{种子.threshold}}");

        JSONObject rules = new JSONObject();
        rules.put("conditions", new JSONArray(List.of(condition)));

        JSONObject field = new JSONObject();
        field.put("field", "name");
        field.put("visibility_rules", rules);

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray(List.of(field)));
        nodeData.put("formContentFormat", "请填写");

        run(chain(seedNode("seed", "种子", seed, List.of("flag", "threshold")),
                        nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("seed", "form"), Map.of());

        Map<String, Object> reset = formFieldList().getFirst();
        @SuppressWarnings("unchecked")
        Map<String, Object> resetRules = (Map<String, Object>) reset.get("visibility_rules");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> conditions = (List<Map<String, Object>>) resetRules.get("conditions");
        Map<String, Object> resolved = conditions.getFirst();

        assertThat(resolved.get("_left")).isEqualTo(true);
        assertThat(resolved.get("value")).isEqualTo("5");
    }

    @Test
    void 指向本节点的显隐条件不解析左值() {
        JSONObject condition = new JSONObject();
        condition.put("field", List.of("form", "name"));

        JSONObject rules = new JSONObject();
        rules.put("conditions", new JSONArray(List.of(condition)));

        JSONObject field = new JSONObject();
        field.put("field", "name");
        field.put("visibility_rules", rules);

        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray(List.of(field)));
        nodeData.put("formContentFormat", "请填写");

        run(chain(nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("form"), Map.of());

        @SuppressWarnings("unchecked")
        Map<String, Object> resetRules =
                (Map<String, Object>) formFieldList().getFirst().get("visibility_rules");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> conditions = (List<Map<String, Object>>) resetRules.get("conditions");

        assertThat(conditions.getFirst()).doesNotContainKey("_left");
    }

    @Test
    void 模板渲染失败时回退原文() {
        // {{form}} 不是已声明的变量，渲染会失败，应原样返回而不是让节点失败
        JSONObject nodeData = new JSONObject();
        nodeData.put("formFieldList", new JSONArray());
        nodeData.put("formContentFormat", "请填写：{{form}}");

        Execution execution = run(
                chain(nodeWithData("form", NodeType.FORM.getKey(), "表单", nodeData)),
                chainEdges("form"), Map.of());

        assertThat(execution.signal()).isEqualTo(Signal.FORM);
        assertThat(formContent().toMap()).containsEntry("formContentFormat", "请填写：{{form}}");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> formFieldList() {
        return (List<Map<String, Object>>) formContent().toMap().get("formFieldList");
    }

    private static String stackOf(List<Throwable> throwables) {
        if (throwables.isEmpty()) {
            return "(无)";
        }
        StringBuilder text = new StringBuilder();
        for (StackTraceElement element : throwables.getFirst().getStackTrace()) {
            text.append("\n  at ").append(element);
        }
        return text.toString();
    }
}
