package com.maxkb4j.workflow.context;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;

import java.util.List;
import java.util.Map;

/**
 * 节点作用域：节点与执行引擎之间唯一的交互面。
 *
 * <p>节点不持有工作流对象、不直接碰上下文实现，只通过本类读写变量、解析引用、
 * 渲染提示词、输出内容块。依赖注入由节点工厂在构造节点时完成，
 * 运行时协作全部收敛在这里。</p>
 */
public final class NodeScope {

    private final Execution execution;
    private final String nodeId;
    private final PromptRenderer promptRenderer;

    public NodeScope(Execution execution, String nodeId) {
        this.execution = execution;
        this.nodeId = nodeId;
        this.promptRenderer = new PromptRenderer(execution.graph(), execution.context());
    }

    public String nodeId() {
        return nodeId;
    }

    public Execution execution() {
        return execution;
    }

    public WorkflowGraph graph() {
        return execution.graph();
    }

    public WorkflowContext context() {
        return execution.context();
    }

    /**
     * 节点定义（图上的原始节点数据）。
     */
    public LfNode definition() {
        return execution.graph().node(nodeId);
    }

    public JSONObject properties() {
        LfNode node = definition();
        return node == null ? new JSONObject() : node.getProperties();
    }

    /**
     * 节点配置数据（properties.nodeData）。
     */
    public JSONObject nodeData() {
        return WorkflowGraph.nodeData(definition());
    }

    /**
     * 把节点配置反序列化为强类型参数。
     */
    public <P> P params(Class<P> type) {
        return nodeData().toJavaObject(type);
    }

    /**
     * 工作流级参数，由调用方在启动执行时传入。
     */
    public Map<String, Object> parameters() {
        return execution.parameters();
    }

    /**
     * 读取工作流级参数。
     */
    public Object parameter(String key) {
        return execution.parameters().get(key);
    }

    /**
     * 写入本节点的输出变量。
     */
    public void write(String key, Object value) {
        execution.context().write(nodeId, key, value);
    }

    /**
     * 批量写入本节点的输出变量。
     */
    public void writeAll(Map<String, Object> values) {
        execution.context().writeAll(nodeId, values);
    }

    /**
     * 写入指定作用域（global / chat / loop 或其他节点 id）。
     */
    public void writeTo(String scope, String key, Object value) {
        execution.context().write(scope, key, value);
    }

    /**
     * 读取本节点的输出变量。
     */
    public Object read(String key) {
        return execution.context().read(nodeId, key);
    }

    /**
     * 读取指定作用域的变量。
     */
    public Object readFrom(String scope, String key) {
        return execution.context().read(scope, key);
    }

    /**
     * 按 {@code [scope, field...]} 路径解析引用。
     */
    public Object resolve(List<String> reference) {
        return execution.context().resolve(reference);
    }

    /**
     * 渲染提示词模板。
     */
    public String renderPrompt(String template) {
        return promptRenderer.render(template);
    }

    /**
     * 渲染提示词模板，额外变量覆盖上下文同名变量。
     */
    public String renderPrompt(String template, Map<String, Object> extra) {
        return promptRenderer.render(template, extra);
    }

    /**
     * 当前可用的全部模板变量，供需要自行替换变量的调用方使用。
     */
    public Map<String, Object> promptVariables() {
        return promptRenderer.variables();
    }

    /**
     * 输出一个内容块。
     */
    public void emit(Content content) {
        execution.write(content);
    }
}
