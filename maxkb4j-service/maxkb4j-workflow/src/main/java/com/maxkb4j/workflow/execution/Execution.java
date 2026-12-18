package com.maxkb4j.workflow.execution;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.registry.NodeRegistry;
import com.maxkb4j.workflow.signal.Signal;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 工作流执行引擎，对应 Python 版 {@code workflow_manage.WorkflowManage}。
 *
 * <p>引擎是<b>被动</b>的：它不跑调度循环，而是由节点在收口时主动调用
 * {@link #nextNodes(List)} 与 {@link #assertionEnd(Throwable)}。引擎只负责四件事：</p>
 * <ul>
 *   <li>并发派发——每个节点一个任务，多分支天然并行；</li>
 *   <li>AND 汇聚——上游全部结束才放行，且本轮只派发一次；</li>
 *   <li>信号与取消——信号只作用于本执行层，子执行（循环体）各自独立；</li>
 *   <li>收敛判定——没有在途节点时结束，并回调首个未被捕获的异常。</li>
 * </ul>
 *
 * <p>校验与登记必须在同一把锁内完成，否则多个上游同时结束时 AND 节点会被重复派发；
 * 而回调放到锁外，避免回调里再触碰本执行造成重入。</p>
 */
@Slf4j
public final class Execution {

    /** 节点详情中承载节点 id 的键，用于在上一轮详情里定位起点节点。 */
    private static final String NODE_ID_KEY = RuntimeDetailField.NODE_ID;

    private final WorkflowGraph graph;
    private final WorkflowContext context;
    private final NodeRegistry registry;
    private final ExecutionCallback callback;
    private final Map<String, Object> parameters;
    private final Executor executor;
    private final boolean ownsExecutor;
    /** 上一轮已执行节点的详情，续跑时据此保留暂停前的内容。 */
    private final List<Map<String, Object>> priorDetails;

    private final Object lock = new Object();
    private final Map<String, WorkflowNode> nodes = new LinkedHashMap<>();
    private final List<Content> contents = Collections.synchronizedList(new ArrayList<>());
    private final CompletableFuture<Void> completion = new CompletableFuture<>();

    private volatile Signal signal = Signal.NONE;
    private String startNodeId;
    private Throwable error;
    private boolean done;

    public Execution(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                     ExecutionCallback callback, Map<String, Object> parameters,
                     List<Map<String, Object>> priorDetails, Executor executor) {
        this.graph = graph;
        this.context = context;
        this.registry = registry;
        this.callback = callback == null ? ExecutionCallback.noop() : callback;
        this.parameters = copyParameters(parameters);
        this.priorDetails = priorDetails == null ? List.of() : List.copyOf(priorDetails);
        this.executor = executor;
        this.ownsExecutor = false;
    }

    private Execution(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                      ExecutionCallback callback, Map<String, Object> parameters,
                      List<Map<String, Object>> priorDetails) {
        this.graph = graph;
        this.context = context;
        this.registry = registry;
        this.callback = callback == null ? ExecutionCallback.noop() : callback;
        this.parameters = copyParameters(parameters);
        this.priorDetails = priorDetails == null ? List.of() : List.copyOf(priorDetails);
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        this.ownsExecutor = true;
    }

    /**
     * 参数值允许为 null，因此不能用 {@code Map.copyOf}。
     */
    private static Map<String, Object> copyParameters(Map<String, Object> parameters) {
        return parameters == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
    }

    /**
     * 创建执行，节点任务跑在虚拟线程上。
     */
    public static Execution create(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                                   ExecutionCallback callback, Map<String, Object> parameters) {
        return new Execution(graph, context, registry, callback, parameters, List.of());
    }

    /**
     * 创建执行，节点任务跑在虚拟线程上，并带上上一轮的节点详情用于续跑合并。
     */
    public static Execution create(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                                   ExecutionCallback callback, Map<String, Object> parameters,
                                   List<Map<String, Object>> priorDetails) {
        return new Execution(graph, context, registry, callback, parameters, priorDetails);
    }

    /**
     * 创建执行，节点任务跑在指定执行器上。
     */
    public static Execution create(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                                   ExecutionCallback callback, Map<String, Object> parameters,
                                   Executor executor) {
        return new Execution(graph, context, registry, callback, parameters, List.of(), executor);
    }

    /**
     * 创建执行，节点任务跑在指定执行器上，并带上上一轮的节点详情用于续跑合并。
     */
    public static Execution create(WorkflowGraph graph, WorkflowContext context, NodeRegistry registry,
                                   ExecutionCallback callback, Map<String, Object> parameters,
                                   List<Map<String, Object>> priorDetails, Executor executor) {
        return new Execution(graph, context, registry, callback, parameters, priorDetails, executor);
    }

    // ==================== 访问器 ====================

    public WorkflowGraph graph() {
        return graph;
    }

    public WorkflowContext context() {
        return context;
    }

    public Map<String, Object> parameters() {
        return parameters;
    }

    public Signal signal() {
        return signal;
    }

    /**
     * 首个未被捕获的节点异常；无异常时为 null。
     */
    public Throwable error() {
        synchronized (lock) {
            return error;
        }
    }

    /**
     * 已实例化的节点，按派发顺序。
     */
    public List<WorkflowNode> executedNodes() {
        synchronized (lock) {
            return List.copyOf(nodes.values());
        }
    }

    // ==================== 启动与派发 ====================

    /**
     * 从指定节点启动执行。
     *
     * <p>起始节点是显式指定的（首次执行或断点续跑），因此不套用 AND 汇聚门禁——
     * 续跑时上游并未在本轮执行过，按汇聚规则会被拦住，导致没有任何节点运行。</p>
     */
    public void run(String startNodeId) {
        LfNode start = graph.node(startNodeId);
        if (start == null) {
            throw new IllegalArgumentException("开始节点不存在: " + startNodeId);
        }
        this.startNodeId = startNodeId;
        List<WorkflowNode> instances;
        synchronized (lock) {
            instances = instantiate(List.of(start), true);
        }
        if (instances.isEmpty()) {
            // 没有节点被派发时不会有人调用 assertionEnd，必须在此主动收敛，避免 await 等到超时
            assertionEnd(null);
            return;
        }
        instances.forEach(this::runAsync);
    }

    /**
     * 派发后继节点。取消信号下不再派发。
     *
     * <p>实例化失败（如节点类型未注册）不能吞掉：调用方此刻已处于节点收口流程中，
     * 异常若向上抛会被已完成的节点吞没，执行将永不收敛。这里转为记录错误并尝试收敛。</p>
     */
    public void nextNodes(List<LfNode> candidates) {
        if (signal == Signal.CANCELLED || candidates == null || candidates.isEmpty()) {
            return;
        }
        List<WorkflowNode> instances;
        try {
            synchronized (lock) {
                instances = instantiate(candidates, false);
            }
        } catch (RuntimeException e) {
            assertionEnd(e);
            return;
        }
        instances.forEach(this::runAsync);
    }

    /**
     * 过滤可执行节点并实例化。调用方必须已持有锁。
     *
     * @param explicit 是否为显式指定的起始节点；显式节点跳过 AND 汇聚门禁
     */
    private List<WorkflowNode> instantiate(List<LfNode> candidates, boolean explicit) {
        List<WorkflowNode> instances = new ArrayList<>(candidates.size());
        for (LfNode candidate : candidates) {
            if (WorkflowGraph.isDisabled(candidate) || (!explicit && !isExecutable(candidate))) {
                continue;
            }
            WorkflowNode node = registry.create(candidate, new NodeScope(this, candidate.getId()));
            if (explicit) {
                // 显式起始节点就是上一轮暂停的位置：把旧详情交给它，节点据此合并跨轮次累积的内容。
                // 必须在实例化时设置——节点在执行过程中就会写详情，等到汇总时再给就晚了。
                int positionIndex = indexOfPriorNode(candidate.getId());
                if (positionIndex >= 0) {
                    node.priorDetail(priorDetails.get(positionIndex));
                }
            }
            nodes.put(node.id(), node);
            context.markStarted(node.id());
            instances.add(node);
        }
        return instances;
    }

    /**
     * AND 汇聚节点需等所有直接上游都结束（含上一轮已结束的），且本轮只派发一次。
     */
    private boolean isExecutable(LfNode candidate) {
        if (!WorkflowGraph.isAndJoin(candidate)) {
            return true;
        }
        if (nodes.containsKey(candidate.getId())) {
            return false;
        }
        return graph.upstreamNodeIds(candidate.getId()).stream().allMatch(context::isFinished);
    }

    private void runAsync(WorkflowNode node) {
        executor.execute(node::run);
    }

    // ==================== 结束登记与收敛 ====================

    /**
     * 节点执行结束（表单等待提交不算结束）。
     */
    public void markNodeFinished(String nodeId, NodeStatus status) {
        context.markFinished(nodeId, status.name());
    }

    /**
     * 尝试收敛：无在途节点时结束执行。
     */
    public void assertionEnd(Throwable error) {
        synchronized (lock) {
            if (error != null && this.error == null) {
                this.error = error;
            }
            if (done || hasActiveNode()) {
                return;
            }
            done = true;
        }
        end(this.error);
    }

    private boolean hasActiveNode() {
        for (WorkflowNode node : nodes.values()) {
            if (node.isActive()) {
                return true;
            }
        }
        return false;
    }

    private void end(Throwable error) {
        if (ownsExecutor && executor instanceof ExecutorService service) {
            // 只能 shutdown 不能 close：close 会等待所有任务结束，而本方法就跑在节点任务里，会自锁
            service.shutdown();
        }
        try {
            callback.onComplete(this, error);
        } finally {
            // 回调先于 future 完成：await() 返回即意味着调用方已收到结束事件
            completion.complete(null);
        }
    }

    /**
     * 等待执行收敛。超时后取消全部在途节点，避免调用方永久阻塞。
     */
    public void await(long timeout, TimeUnit unit) {
        try {
            completion.get(timeout, unit);
        } catch (TimeoutException e) {
            log.warn("工作流执行超时（{} {}），取消全部在途节点", timeout, unit);
            cancel();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cancel();
        } catch (ExecutionException e) {
            log.error("工作流执行异常结束", e.getCause());
            cancel();
        }
    }

    // ==================== 信号与取消 ====================

    /**
     * 写入控制流信号，只作用于本执行层。
     */
    public void signal(Signal newSignal) {
        this.signal = newSignal;
        if (newSignal == Signal.CANCELLED) {
            cancelNodes();
        }
    }

    /**
     * 取消整个执行，向下传播到所有在途节点。
     */
    public void cancel() {
        synchronized (lock) {
            if (signal == Signal.CANCELLED) {
                return;
            }
            signal = Signal.CANCELLED;
        }
        cancelNodes();
    }

    private void cancelNodes() {
        List<WorkflowNode> snapshot;
        synchronized (lock) {
            snapshot = List.copyOf(nodes.values());
        }
        snapshot.forEach(WorkflowNode::cancel);
    }

    // ==================== 输出 ====================

    /**
     * 输出一个内容块。
     */
    public void write(Content content) {
        contents.add(content);
        callback.onNext(this, content);
    }

    /**
     * 本执行已输出的内容块，按输出顺序。
     */
    public List<Content> contents() {
        synchronized (contents) {
            return List.copyOf(contents);
        }
    }

    /**
     * 节点运行详情：续跑时保留上一轮已执行节点的详情，本轮节点在其后接续。
     *
     * <p>起点节点是上一轮暂停的位置，它的新详情替换暂停时留下的那条；
     * 其余本轮节点依次追加，序号从起点节点的位置往后排，避免序号回退。</p>
     */
    public List<Map<String, Object>> details() {
        List<WorkflowNode> current = executedNodes();
        List<Map<String, Object>> merged = new ArrayList<>(priorDetails);
        int positionIndex = indexOfPriorNode(startNodeId);
        int offset = positionIndex >= 0 ? positionIndex : priorDetails.size();

        for (int i = 0; i < current.size(); i++) {
            Map<String, Object> detail = current.get(i).getDetail(offset + i);
            if (i == 0 && positionIndex >= 0) {
                merged.set(positionIndex, detail);
            } else {
                merged.add(detail);
            }
        }
        return merged;
    }

    /**
     * 起点节点在上一轮详情里的位置；不存在时返回 -1，本轮详情整体追加在后面。
     */
    private int indexOfPriorNode(String nodeId) {
        if (nodeId == null) {
            return -1;
        }
        for (int i = 0; i < priorDetails.size(); i++) {
            if (nodeId.equals(priorDetails.get(i).get(NODE_ID_KEY))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 汇总本执行已运行节点的 token 用量：{@code [promptTokens, completionTokens]}。
     */
    public int[] usage() {
        int prompt = 0;
        int completion = 0;
        for (WorkflowNode node : executedNodes()) {
            int[] usage = node.usage();
            prompt += usage[0];
            completion += usage[1];
        }
        return new int[]{prompt, completion};
    }
}
