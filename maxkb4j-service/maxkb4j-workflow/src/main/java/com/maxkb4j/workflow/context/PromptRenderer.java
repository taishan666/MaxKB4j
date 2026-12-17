package com.maxkb4j.workflow.context;

import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfNode;
import dev.langchain4j.model.input.PromptTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * 提示词渲染，对应 Python 版 {@code WorkflowManage.generate_prompt}。
 *
 * <p>模板里的变量按「作用域.字段」引用：{@code global.x}、{@code chat.x}、{@code loop.x}
 * 以及 {@code 节点显示名.字段}。变量表由两部分合并而成：</p>
 * <ul>
 *   <li>图上声明的字段——保证节点尚未执行时变量也存在（取空串），渲染不会因缺变量而失败；</li>
 *   <li>上下文里已写入的值——覆盖声明的默认值。</li>
 * </ul>
 */
public final class PromptRenderer {

    private final WorkflowGraph graph;
    private final WorkflowContext context;

    public PromptRenderer(WorkflowGraph graph, WorkflowContext context) {
        this.graph = graph;
        this.context = context;
    }

    /**
     * 渲染模板。模板为空时返回空串。
     */
    public String render(String template) {
        return render(template, Map.of());
    }

    /**
     * 渲染模板，额外变量覆盖上下文同名变量。
     */
    public String render(String template, Map<String, Object> extra) {
        if (template == null || template.isBlank()) {
            return "";
        }
        Map<String, Object> variables = variables();
        if (extra != null) {
            variables.putAll(extra);
        }
        return PromptTemplate.from(template).apply(variables).text();
    }

    /**
     * 构建模板变量表。
     */
    public Map<String, Object> variables() {
        Map<String, Object> variables = new HashMap<>();

        putScope(variables, WorkflowContext.GLOBAL, WorkflowContext.GLOBAL);
        putScope(variables, WorkflowContext.CHAT, WorkflowContext.CHAT);
        putScope(variables, WorkflowContext.LOOP, WorkflowContext.LOOP);

        // 先按声明铺底：节点未执行时变量也占位为空串
        for (LfNode node : graph.nodes()) {
            String name = WorkflowGraph.nodeName(node);
            if (name == null) {
                continue;
            }
            for (String field : WorkflowGraph.declaredFields(node)) {
                variables.put(name + "." + field, "");
            }
            for (String field : WorkflowGraph.declaredGlobalFields(node)) {
                variables.putIfAbsent(WorkflowContext.GLOBAL + "." + field, "");
            }
            for (String field : WorkflowGraph.declaredChatFields(node)) {
                variables.putIfAbsent(WorkflowContext.CHAT + "." + field, "");
            }
        }

        // 再用实际写入的节点变量覆盖
        for (String scope : context.scopeNames()) {
            if (WorkflowContext.GLOBAL.equals(scope)
                    || WorkflowContext.CHAT.equals(scope)
                    || WorkflowContext.LOOP.equals(scope)) {
                continue;
            }
            LfNode node = graph.node(scope);
            String name = node == null ? null : WorkflowGraph.nodeName(node);
            if (name == null) {
                continue;
            }
            context.scope(scope).forEach((key, value) ->
                    variables.put(name + "." + key, value == null ? "" : value));
        }

        return variables;
    }

    private void putScope(Map<String, Object> variables, String scope, String prefix) {
        context.scope(scope).forEach((key, value) ->
                variables.put(prefix + "." + key, value == null ? "" : value));
    }
}
