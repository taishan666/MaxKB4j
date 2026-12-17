package com.maxkb4j.workflow.registry;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 节点注册表：按节点类型 key 找到对应的工厂。
 *
 * <p>所有 {@link NodeFactory} Bean 在构造时一次性注册，运行时只做查表。
 * 未注册的节点类型在派发时抛错，而不是静默跳过。</p>
 */
@Component
public class NodeRegistry {

    private final Map<String, NodeFactory> factories = new ConcurrentHashMap<>();

    public NodeRegistry(List<NodeFactory> factoryBeans) {
        for (NodeFactory factory : factoryBeans) {
            for (NodeType type : factory.types()) {
                NodeFactory previous = factories.put(type.getKey(), factory);
                if (previous != null && previous != factory) {
                    throw new IllegalStateException("节点类型重复注册: " + type.getKey());
                }
            }
        }
    }

    /**
     * 创建节点实例。
     *
     * @throws IllegalStateException 节点类型未注册
     */
    public WorkflowNode create(LfNode definition, NodeScope scope) {
        NodeFactory factory = factories.get(definition.getType());
        if (factory == null) {
            throw new IllegalStateException("节点类型未注册: type=" + definition.getType()
                    + ", nodeId=" + definition.getId());
        }
        return factory.create(definition, scope);
    }

    public boolean supports(String typeKey) {
        return factories.containsKey(typeKey);
    }
}
