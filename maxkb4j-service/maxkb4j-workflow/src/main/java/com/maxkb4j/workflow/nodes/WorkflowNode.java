package com.maxkb4j.workflow.nodes;

import com.maxkb4j.common.domain.vo.Answer;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.execution.CancelledException;
import com.maxkb4j.workflow.graph.Anchor;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LfEdge;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.message.NodeInfo;
import com.maxkb4j.workflow.message.Position;
import com.maxkb4j.workflow.message.ProgressContent;
import com.maxkb4j.workflow.signal.Signal;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import static com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;
import static com.maxkb4j.workflow.consts.WorkflowConstants.ViewType;

/**
 * 工作流节点基类，对应 Python 版 {@code i_node.INode}。
 *
 * <p>节点是自包含的：配置解析、业务逻辑、生命周期收口都在这一个类里。
 * 子类只需实现 {@link #execute()}，其余由模板方法固化：</p>
 * <ol>
 *   <li>{@link #run()} 记录起始时间、置运行中状态，并兜底取消与异常；</li>
 *   <li>{@link #doRun()} 发进度块 → {@link #execute()} → {@link #complete} 成功收口；</li>
 *   <li>{@link #complete} 幂等，一次性完成状态落定、异常信息写入、结束登记、
 *       锚点分发与执行收敛判定。</li>
 * </ol>
 *
 * <p>需要由外部回调驱动完成的节点（循环、子应用）覆写 {@link #doRun()}，
 * 在回调里自行调用 {@link #complete}。</p>
 *
 * <p>实例每次派发都新建，不复用，因此可以安全持有可变运行状态。</p>
 */
@Slf4j
public abstract class WorkflowNode {

    /** 节点上下文中承载异常信息的键，下游异常分支与详情统一从这里读。 */
    protected static final String EXCEPTION_MESSAGE_KEY = RuntimeDetailField.EXCEPTION_MESSAGE_SNAKE;

    private final LfNode definition;
    private final NodeScope scope;
    private final Map<String, Object> detail = new LinkedHashMap<>();
    private final Map<String, Object> data = new LinkedHashMap<>();
    private final AtomicBoolean completed = new AtomicBoolean(false);

    private volatile NodeStatus status = NodeStatus.BEFORE_RUNNING;
    private volatile boolean cancelled;
    private volatile String errMessage = "";
    private Map<String, Object> priorDetail;
    private long startTime;

    protected WorkflowNode(LfNode definition, NodeScope scope) {
        this.definition = definition;
        this.scope = scope;
    }

    // ==================== 标识与配置 ====================

    public String id() {
        return definition.getId();
    }

    public String type() {
        return definition.getType();
    }

    public LfNode definition() {
        return definition;
    }

    public NodeScope scope() {
        return scope;
    }

    public String nodeName() {
        return WorkflowGraph.nodeName(definition);
    }

    // ==================== 运行状态 ====================

    /**
     * 节点是否仍在执行中（尚未收口）。执行引擎据此判定是否还有在途节点。
     */
    public boolean isActive() {
        return !completed.get();
    }

    /**
     * 运行时详情，落库并展示给前端。
     */
    protected Map<String, Object> detail() {
        return detail;
    }

    /**
     * 运行时数据（token 用量等），不直接展示。
     */
    protected Map<String, Object> data() {
        return data;
    }

    /**
     * 上一轮暂停时本节点留下的详情。节点可据此合并自己跨轮次累积的内容
     * （如循环节点已完成的迭代），避免续跑时被整条替换而丢失。
     */
    public void priorDetail(Map<String, Object> priorDetail) {
        this.priorDetail = priorDetail;
    }

    /**
     * 上一轮暂停时本节点留下的详情；首次执行时为 null。
     */
    protected Map<String, Object> priorDetail() {
        return priorDetail;
    }

    // ==================== 生命周期 ====================

    /**
     * 模板方法入口，由执行引擎投递到线程池执行。
     */
    public final void run() {
        startTime = System.currentTimeMillis();
        status = NodeStatus.BEFORE_RUNNING;
        try {
            doRun();
        } catch (CancelledException e) {
            complete(NodeStatus.CANCELLED, null, null, null);
        } catch (Exception e) {
            complete(NodeStatus.FAIL, null, e, null);
        }
    }

    /**
     * 默认执行流程：发进度块 → 业务逻辑 → 成功收口。
     * 需要外部回调驱动完成的节点覆写本方法。
     */
    protected void doRun() throws Exception {
        emitProgress();
        execute();
        complete(NodeStatus.SUCCESS, null, null, null);
    }

    /**
     * 节点业务逻辑。
     */
    protected abstract void execute() throws Exception;

    /**
     * 节点收口的唯一出口，幂等。
     *
     * @param status  结束状态
     * @param anchors 下游锚点；为 null 时按状态取成功/异常锚点
     * @param error   异常；无异常时为 null
     * @param signal  控制流信号；非 NONE 时不再派发后继
     */
    protected final void complete(NodeStatus status, List<Anchor> anchors, Throwable error, Signal signal) {
        if (!completed.compareAndSet(false, true)) {
            return;
        }
        this.status = status;
        Throwable reportable = error;

        if (status == NodeStatus.FAIL) {
            errMessage = error == null ? "" : errorMessage(error);
            scope.write(EXCEPTION_MESSAGE_KEY, errMessage);
            if (WorkflowGraph.isExceptionEnabled(definition)) {
                // 开启异常分支：走异常锚点，且不上报为执行错误
                reportable = null;
                anchors = anchors == null ? List.of(failAnchor()) : anchors;
            } else {
                anchors = List.of();
            }
        }

        detail.put(RuntimeDetailField.RUN_TIME, (System.currentTimeMillis() - startTime) / 1000F);

        // 表单等待提交只是暂停，不算执行结束；需在派发下游前登记，供 AND 汇聚判断
        if (signal != Signal.FORM) {
            scope.execution().markNodeFinished(id(), status);
        }

        if (signal != null && signal != Signal.NONE) {
            scope.execution().signal(signal);
            anchors = List.of();
        }

        if (anchors == null) {
            boolean succeeded = status == NodeStatus.SUCCESS || status == NodeStatus.CANCELLED;
            anchors = List.of(succeeded ? successAnchor() : failAnchor());
        }

        dispatch(anchors);
        scope.execution().assertionEnd(reportable);
    }

    /**
     * 按锚点把后继节点交给执行引擎。
     */
    private void dispatch(List<Anchor> anchors) {
        if (anchors.isEmpty()) {
            return;
        }
        List<LfEdge> edges = scope.graph().downstreamEdges(id());
        if (edges.isEmpty()) {
            return;
        }

        Set<String> wanted = new HashSet<>();
        for (Anchor anchor : anchors) {
            wanted.add(anchor.value());
        }

        Set<String> known = new HashSet<>();
        Set<String> seen = new LinkedHashSet<>();
        List<LfNode> targets = new ArrayList<>();
        for (LfEdge edge : edges) {
            if (edge.getSourceAnchorId() != null) {
                known.add(edge.getSourceAnchorId());
            }
            if (!wanted.contains(edge.getSourceAnchorId())) {
                continue;
            }
            String targetId = edge.getTargetNodeId();
            if (targetId == null || !seen.add(targetId)) {
                continue;
            }
            LfNode target = scope.graph().node(targetId);
            if (target != null) {
                targets.add(target);
            }
        }

        Set<String> unmatched = new HashSet<>(wanted);
        unmatched.removeAll(known);
        if (!unmatched.isEmpty() && !known.isEmpty()) {
            log.warn("node [{}]: anchors {} matched no edges, known={}", id(), unmatched, known);
        }

        scope.execution().nextNodes(targets);
    }

    // ==================== 锚点 ====================

    protected final Anchor successAnchor() {
        return Anchor.success(id());
    }

    protected final Anchor failAnchor() {
        return Anchor.fail(id());
    }

    protected final Anchor branchAnchor(String branchId) {
        return Anchor.branch(id(), branchId);
    }

    // ==================== 取消 ====================

    /**
     * 请求取消本节点。幂等，不触发后继派发。
     */
    public void cancel() {
        cancelled = true;
        if (status == NodeStatus.BEFORE_RUNNING || status == NodeStatus.RUNNING) {
            status = NodeStatus.CANCELLED;
        }
    }

    /**
     * 检查是否已取消，已取消则抛出 {@link CancelledException}。
     * 长耗时节点应周期性调用。
     */
    protected final void checkCancelled() {
        if (isCancelled()) {
            throw new CancelledException();
        }
    }

    /**
     * 是否已被取消。流式回调里用它短路，不抛异常。
     */
    protected final boolean isCancelled() {
        return cancelled || scope.execution().signal() == Signal.CANCELLED;
    }

    // ==================== 输出 ====================

    protected final NodeInfo nodeInfo() {
        return new NodeInfo(id(), nodeName(), status);
    }

    protected final void emitProgress() {
        scope.emit(new ProgressContent(id(), NodeStatus.BEFORE_RUNNING, nodeInfo(), Position.of(id())));
    }

    protected final void emit(Content content) {
        scope.emit(content);
    }

    /**
     * 运行时节点 id：默认即节点 id，循环迭代会追加下标。
     */
    public String runtimeNodeId() {
        Object value = detail.get(RuntimeDetailField.RUNTIME_NODE_ID);
        return value == null ? id() : value.toString();
    }

    /**
     * 节点运行详情。
     */
    public Map<String, Object> getDetail(int index) {
        Map<String, Object> result = new LinkedHashMap<>(detail);
        result.put(RuntimeDetailField.INDEX, index);
        result.put(RuntimeDetailField.NODE_ID, id());
        result.put(RuntimeDetailField.NAME, nodeName() == null ? type() : nodeName());
        result.put(RuntimeDetailField.TYPE, type());
        result.put(RuntimeDetailField.STATUS, status.name());
        result.put(RuntimeDetailField.ERR_MESSAGE, errMessage);
        result.put(RuntimeDetailField.UP_NODE_ID_LIST, scope.graph().upstreamNodeIds(id()));
        result.put(RuntimeDetailField.RUNTIME_NODE_ID, runtimeNodeId());
        return result;
    }

    /**
     * 节点产出的回答列表；非结果节点返回空列表。
     */
    public List<Answer> answers(String chatRecordId) {
        if (!Boolean.TRUE.equals(detail.get(NodeField.IS_RESULT))) {
            return List.of();
        }
        boolean reasoningEnabled = Boolean.TRUE.equals(detail.get(NodeField.REASONING_CONTENT_ENABLE));
        return List.of(Answer.builder()
                .content(String.valueOf(detail.getOrDefault(NodeField.ANSWER, "")))
                .reasoningContent(reasoningEnabled
                        ? String.valueOf(detail.getOrDefault(NodeField.REASONING_CONTENT, ""))
                        : "")
                .chatRecordId(chatRecordId)
                .viewType(ViewType.MANY_VIEW)
                .build());
    }

    /**
     * 记录 token 用量。
     */
    protected final void recordUsage(int promptTokens, int completionTokens) {
        data.put(NodeField.MESSAGE_TOKENS, promptTokens);
        data.put(NodeField.ANSWER_TOKENS, completionTokens);
    }

    /**
     * 本节点的 token 用量：{@code [promptTokens, completionTokens]}。
     */
    public int[] usage() {
        return new int[]{
                intValue(data.get(NodeField.MESSAGE_TOKENS)),
                intValue(data.get(NodeField.ANSWER_TOKENS))
        };
    }

    private static int intValue(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private static String errorMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.toString() : message;
    }
}
