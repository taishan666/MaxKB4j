package com.maxkb4j.workflow.context;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流变量上下文，对应 Python 版 {@code WorkflowManage.context}。
 *
 * <p>唯一的变量通道：所有产物按 {@code context[scope][key]} 存放，scope 为节点 id 或
 * 具名作用域（{@code global} / {@code chat} / {@code loop}）。节点不再各自持有变量表，
 * 引用解析也只有 {@link #resolve(List)} 一条路径。</p>
 *
 * <p>父子链对应 Python 的 {@code LoopWorkFlowManage}：写入时若 scope 不属于本层节点，
 * 交给父层；读取时本层优先，取不到再向上找。循环体与子工作流由此获得对祖先变量的可见性，
 * 同时不会把祖先的节点变量复制一份。</p>
 */
public final class WorkflowContext {

    /** 全局变量作用域。 */
    public static final String GLOBAL = "global";
    /** 会话变量作用域。 */
    public static final String CHAT = "chat";
    /** 循环变量作用域。 */
    public static final String LOOP = "loop";

    private final WorkflowContext parent;
    private final Set<String> localNodes;
    private final boolean ownsAll;
    private final Map<String, Map<String, Object>> scopes = new ConcurrentHashMap<>();
    private final Map<String, String> finishedNodes = new ConcurrentHashMap<>();

    /**
     * 变量值允许为 null（节点产物天然可能为空），因此内层不能用 ConcurrentHashMap。
     * 作用域表本身只在派发与收口时增删，外层仍用并发容器。
     */
    private static Map<String, Object> newScope() {
        return Collections.synchronizedMap(new LinkedHashMap<>());
    }

    public WorkflowContext(Set<String> localNodes, WorkflowContext parent) {
        this(localNodes, parent, false);
    }

    private WorkflowContext(Set<String> localNodes, WorkflowContext parent, boolean ownsAll) {
        this.localNodes = localNodes == null ? Set.of() : Set.copyOf(localNodes);
        this.parent = parent;
        this.ownsAll = ownsAll;
    }

    /**
     * 根上下文：所有 scope 都属于本层。
     */
    public static WorkflowContext root() {
        return new WorkflowContext(null, null, true);
    }

    /**
     * 本层是否拥有该 scope。根上下文拥有全部 scope；子上下文只拥有自己的节点。
     */
    protected boolean owns(String scope) {
        return ownsAll || localNodes.contains(scope);
    }

    /**
     * 写入变量。scope 不属于本层时交给父层，父层为 null 时写在本层。
     */
    public void write(String scope, String key, Object value) {
        if (scope == null || key == null) {
            return;
        }
        if (!owns(scope) && parent != null) {
            parent.write(scope, key, value);
            return;
        }
        scopes.computeIfAbsent(scope, ignored -> newScope()).put(key, value);
    }

    /**
     * 批量写入变量。
     */
    public void writeAll(String scope, Map<String, Object> values) {
        if (scope == null || values == null || values.isEmpty()) {
            return;
        }
        if (!owns(scope) && parent != null) {
            parent.writeAll(scope, values);
            return;
        }
        scopes.computeIfAbsent(scope, ignored -> newScope()).putAll(values);
    }

    /**
     * 追加写入：目标已存在且为字符串时拼接，否则覆盖。
     */
    public void append(String scope, String key, Object value) {
        Object current = read(scope, key);
        if (current instanceof String text && value != null) {
            write(scope, key, text + value);
        } else {
            write(scope, key, value);
        }
    }

    /**
     * 读取变量：本层优先，取不到再向上层查找。
     */
    public Object read(String scope, String key) {
        if (scope == null || key == null) {
            return null;
        }
        Map<String, Object> values = scopes.get(scope);
        if (values != null && values.containsKey(key)) {
            return values.get(key);
        }
        return parent == null ? null : parent.read(scope, key);
    }

    /**
     * 读取整个 scope：祖先在前、本层覆盖同名键。
     */
    public Map<String, Object> scope(String name) {
        Map<String, Object> merged = new LinkedHashMap<>();
        if (parent != null) {
            merged.putAll(parent.scope(name));
        }
        Map<String, Object> local = scopes.get(name);
        if (local != null) {
            merged.putAll(local);
        }
        return merged;
    }

    /**
     * 本层与祖先层中所有已写入过的 scope 名。
     */
    public Set<String> scopeNames() {
        Set<String> names = new LinkedHashSet<>();
        if (parent != null) {
            names.addAll(parent.scopeNames());
        }
        names.addAll(scopes.keySet());
        return names;
    }

    /**
     * 按 {@code [scope, field...]} 路径取值，对应 Python 版 {@code get_reference_field}。
     * 路径可逐层下钻，任意一层不是 Map 时返回 null。
     */
    public Object resolve(List<String> reference) {
        if (reference == null || reference.isEmpty()) {
            return null;
        }
        Object current = scope(reference.getFirst());
        for (int i = 1; i < reference.size(); i++) {
            if (!(current instanceof Map<?, ?> map)) {
                return null;
            }
            current = map.get(reference.get(i));
        }
        return current;
    }

    /**
     * 节点（重新）开始执行：清掉上一次的结束记录，避免 AND 汇聚被提前放行。
     */
    public void markStarted(String nodeId) {
        if (nodeId == null) {
            return;
        }
        finishedNodes.remove(nodeId);
        if (parent != null && !owns(nodeId)) {
            parent.markStarted(nodeId);
        }
    }

    /**
     * 节点执行结束。表单等待提交不算结束，由调用方决定是否登记。
     */
    public void markFinished(String nodeId, String status) {
        if (nodeId == null) {
            return;
        }
        if (!owns(nodeId) && parent != null) {
            parent.markFinished(nodeId, status);
            return;
        }
        finishedNodes.put(nodeId, status);
    }

    /**
     * 已结束节点（nodeId → 状态）。随快照持久化，表单续跑时据此识别上一轮已跑完的上游。
     */
    public Map<String, String> finishedNodes() {
        return Collections.unmodifiableMap(finishedNodes);
    }

    /**
     * 判断某节点是否已在本层或祖先层结束。
     */
    public boolean isFinished(String nodeId) {
        return finishedNodes.containsKey(nodeId)
                || (parent != null && parent.isFinished(nodeId));
    }

    /**
     * 导出快照，供表单/循环断点续跑持久化。
     */
    public Map<String, Object> snapshot() {
        Map<String, Object> snapshot = new HashMap<>();
        scopes.forEach((scope, values) -> snapshot.put(scope, new HashMap<>(values)));
        snapshot.put(FinishedKeys.SCOPE, new HashMap<>(finishedNodes));
        return snapshot;
    }

    /**
     * 从快照恢复：只恢复本层拥有的 scope，其余交由父层持有。
     */
    @SuppressWarnings("unchecked")
    public void restore(Map<String, Object> snapshot) {
        if (snapshot == null) {
            return;
        }
        snapshot.forEach((scope, values) -> {
            if (!(values instanceof Map<?, ?> map)) {
                return;
            }
            if (FinishedKeys.SCOPE.equals(scope)) {
                map.forEach((nodeId, status) -> {
                    if (nodeId != null && status != null) {
                        finishedNodes.put(nodeId.toString(), status.toString());
                    }
                });
                return;
            }
            if (owns(scope) || parent == null) {
                scopes.put(scope, newScope());
                scopes.get(scope).putAll((Map<String, Object>) map);
            }
        });
    }

    /**
     * 快照中承载已结束节点表的保留 scope。
     */
    public static final class FinishedKeys {
        public static final String SCOPE = "__finished_nodes__";

        private FinishedKeys() {
        }
    }
}
