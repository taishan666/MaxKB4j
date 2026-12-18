package com.maxkb4j.workflow.graph;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;
import com.maxkb4j.workflow.consts.WorkflowConstants.Scope;
import com.maxkb4j.workflow.consts.WorkflowConstants.VariableField;
import com.maxkb4j.workflow.logic.LfEdge;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.logic.LogicFlow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工作流图，对应 Python 版 {@code common.Workflow}。
 *
 * <p>在 {@link LogicFlow} 的原始节点/连线之上预先建好索引：按 id 取节点、
 * 按节点取上下游连线。运行时只读这些索引，不在执行过程中反复遍历全量连线。</p>
 */
public final class WorkflowGraph {

    /** 节点属性中 AND 汇聚标记的键名。 */
    private static final String CONDITION_KEY = NodeField.CONDITION;
    /** 节点属性中禁用标记的键名。 */
    private static final String DISABLED_KEY = NodeField.DISABLED;
    /** 节点属性中节点名称的键名。 */
    private static final String NODE_NAME_KEY = RuntimeDetailField.NODE_NAME;
    /** 节点属性中节点数据的键名。 */
    private static final String NODE_DATA_KEY = RuntimeDetailField.NODE_DATA;
    /** AND 汇聚标记值。 */
    private static final String AND = CommonField.AND;
    /** 节点属性中节点配置的键名。 */
    private static final String CONFIG_KEY = NodeField.CONFIG;
    /** 节点配置中输出字段声明的键名。 */
    private static final String FIELDS_KEY = NodeField.FIELDS;
    /** 节点配置中全局变量声明的键名。 */
    private static final String GLOBAL_FIELDS_KEY = ChatField.GLOBAL_FIELDS;
    /** 节点配置中会话变量声明的键名。 */
    private static final String CHAT_FIELDS_KEY = ChatField.CHAT_FIELDS;
    /** 字段声明中字段名的键名。 */
    private static final String FIELD_VALUE_KEY = VariableField.VALUE;
    /** 每个节点都具备的异常信息字段。 */
    private static final String EXCEPTION_MESSAGE_FIELD = RuntimeDetailField.EXCEPTION_MESSAGE_SNAKE;
    /** 全局变量声明在模板里的显示名。 */
    private static final String GLOBAL_FIELD_DISPLAY_NAME = "全局变量";
    /** 会话变量声明在模板里的显示名。 */
    private static final String CHAT_FIELD_DISPLAY_NAME = Scope.CHAT;

    private final List<LfNode> nodes;
    private final List<LfEdge> edges;
    private final Map<String, LfNode> nodeMap;
    private final Map<String, List<LfEdge>> downstream;
    private final Map<String, List<LfEdge>> upstream;
    private final Map<String, String> nameToNodeId;

    private WorkflowGraph(List<LfNode> nodes, List<LfEdge> edges) {
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);

        Map<String, LfNode> nodeMap = new LinkedHashMap<>();
        for (LfNode node : this.nodes) {
            if (node.getId() != null) {
                nodeMap.put(node.getId(), node);
            }
        }
        this.nodeMap = Collections.unmodifiableMap(nodeMap);

        Map<String, List<LfEdge>> downstream = new LinkedHashMap<>();
        Map<String, List<LfEdge>> upstream = new LinkedHashMap<>();
        for (LfEdge edge : this.edges) {
            if (edge.getSourceNodeId() != null) {
                downstream.computeIfAbsent(edge.getSourceNodeId(), k -> new ArrayList<>()).add(edge);
            }
            if (edge.getTargetNodeId() != null) {
                upstream.computeIfAbsent(edge.getTargetNodeId(), k -> new ArrayList<>()).add(edge);
            }
        }
        this.downstream = Collections.unmodifiableMap(downstream);
        this.upstream = Collections.unmodifiableMap(upstream);

        // 提示词里用「节点显示名.字段」引用变量，这里预先建好显示名到节点 id 的映射
        Map<String, String> nameToNodeId = new LinkedHashMap<>();
        for (LfNode node : this.nodes) {
            String name = nodeName(node);
            if (name != null && node.getId() != null) {
                nameToNodeId.putIfAbsent(name, node.getId());
            }
        }
        this.nameToNodeId = Collections.unmodifiableMap(nameToNodeId);
    }

    public static WorkflowGraph of(LogicFlow flow) {
        if (flow == null) {
            return new WorkflowGraph(List.of(), List.of());
        }
        return new WorkflowGraph(
                flow.getNodes() == null ? List.of() : flow.getNodes(),
                flow.getEdges() == null ? List.of() : flow.getEdges());
    }

    public List<LfNode> nodes() {
        return nodes;
    }

    public List<LfEdge> edges() {
        return edges;
    }

    public Set<String> nodeIds() {
        return nodeMap.keySet();
    }

    public LfNode node(String nodeId) {
        return nodeId == null ? null : nodeMap.get(nodeId);
    }

    public boolean contains(String nodeId) {
        return nodeId != null && nodeMap.containsKey(nodeId);
    }

    /**
     * 从指定节点发出的连线。
     */
    public List<LfEdge> downstreamEdges(String nodeId) {
        return downstream.getOrDefault(nodeId, List.of());
    }

    /**
     * 指向指定节点的连线。
     */
    public List<LfEdge> upstreamEdges(String nodeId) {
        return upstream.getOrDefault(nodeId, List.of());
    }

    /**
     * 直接上游节点 id 列表（去重，保持连线声明顺序）。
     */
    public List<String> upstreamNodeIds(String nodeId) {
        Set<String> ids = new LinkedHashSet<>();
        for (LfEdge edge : upstreamEdges(nodeId)) {
            if (edge.getSourceNodeId() != null) {
                ids.add(edge.getSourceNodeId());
            }
        }
        return List.copyOf(ids);
    }

    /**
     * 按显示名反查节点 id，供提示词变量解析使用。
     */
    public String nodeIdByName(String displayName) {
        return nameToNodeId.get(displayName);
    }

    /**
     * 节点显示名。
     */
    public static String nodeName(LfNode node) {
        if (node == null || node.getProperties() == null) {
            return null;
        }
        return node.getProperties().getString(NODE_NAME_KEY);
    }

    /**
     * 节点配置数据（properties.nodeData）。
     */
    public static JSONObject nodeData(LfNode node) {
        if (node == null || node.getProperties() == null) {
            return new JSONObject();
        }
        JSONObject nodeData = node.getProperties().getJSONObject(NODE_DATA_KEY);
        return nodeData == null ? new JSONObject() : nodeData;
    }

    /**
     * 是否为 AND 汇聚节点：需等所有直接上游都结束后才派发。
     */
    public static boolean isAndJoin(LfNode node) {
        JSONObject properties = node == null ? null : node.getProperties();
        return properties != null && AND.equals(properties.getString(CONDITION_KEY));
    }

    /**
     * 节点是否被禁用：禁用节点不实例化、不参与执行。
     */
    public static boolean isDisabled(LfNode node) {
        JSONObject properties = node == null ? null : node.getProperties();
        return properties != null && Boolean.TRUE.equals(properties.getBoolean(DISABLED_KEY));
    }

    /**
     * 节点是否开启了异常分支：开启时异常走异常锚点且不上报为工作流错误。
     */
    public static boolean isExceptionEnabled(LfNode node) {
        JSONObject properties = node == null ? null : node.getProperties();
        return properties != null && Boolean.TRUE.equals(properties.getBoolean(NodeField.ENABLE_EXCEPTION));
    }

    /**
     * 按「显示名 + 字段名」反查字段所属的节点 id 或作用域。
     *
     * <p>对应 Python 版 {@code Workflow.node_field_list} 的查找：表单显隐条件里的
     * {@code {{节点名.字段}}} 模板需要先定位到字段归属，再去上下文取值。</p>
     *
     * @return 节点 id、{@code global}、{@code chat}；未声明时返回 null
     */
    public String fieldOwnerId(String displayName, String fieldName) {
        if (displayName == null || fieldName == null) {
            return null;
        }
        for (LfNode node : nodes) {
            if (displayName.equals(nodeName(node)) && declaredFields(node).contains(fieldName)) {
                return node.getId();
            }
        }
        if (GLOBAL_FIELD_DISPLAY_NAME.equals(displayName)) {
            for (LfNode node : nodes) {
                if (declaredGlobalFields(node).contains(fieldName)) {
                    return Scope.GLOBAL;
                }
            }
        }
        if (CHAT_FIELD_DISPLAY_NAME.equals(displayName)) {
            for (LfNode node : nodes) {
                if (declaredChatFields(node).contains(fieldName)) {
                    return "chat";
                }
            }
        }
        return null;
    }

    /**
     * 节点对外声明的输出字段名，取自 {@code properties.config.fields}。
     *
     * <p>对应 Python 版 {@code init_fields}：提示词里的「节点名.字段」能否被解析，
     * 取决于字段是否在此声明，因此这里必须把声明与实际写入解耦——
     * 节点尚未执行时变量也应当存在（取空串），而不是渲染时报缺失。</p>
     */
    public static List<String> declaredFields(LfNode node) {
        List<String> fields = new ArrayList<>();
        fields.add(EXCEPTION_MESSAGE_FIELD);
        JSONObject properties = node == null ? null : node.getProperties();
        JSONObject config = properties == null ? null : properties.getJSONObject(CONFIG_KEY);
        if (config != null) {
            collectFieldValues(config.getJSONArray(FIELDS_KEY), fields);
        }
        return List.copyOf(fields);
    }

    /**
     * 全局变量声明（{@code properties.config.globalFields}）。
     */
    public static List<String> declaredGlobalFields(LfNode node) {
        return declaredScopedFields(node, GLOBAL_FIELDS_KEY);
    }

    /**
     * 会话变量声明（{@code properties.config.chatFields}）。
     */
    public static List<String> declaredChatFields(LfNode node) {
        return declaredScopedFields(node, CHAT_FIELDS_KEY);
    }

    private static List<String> declaredScopedFields(LfNode node, String key) {
        JSONObject properties = node == null ? null : node.getProperties();
        JSONObject config = properties == null ? null : properties.getJSONObject(CONFIG_KEY);
        if (config == null) {
            return List.of();
        }
        List<String> fields = new ArrayList<>();
        collectFieldValues(config.getJSONArray(key), fields);
        return List.copyOf(fields);
    }

    private static void collectFieldValues(JSONArray array, List<String> target) {
        if (array == null) {
            return;
        }
        for (int i = 0; i < array.size(); i++) {
            JSONObject field = array.getJSONObject(i);
            if (field == null) {
                continue;
            }
            String value = field.getString(FIELD_VALUE_KEY);
            if (value != null && !value.isBlank()) {
                target.add(value);
            }
        }
    }
}
