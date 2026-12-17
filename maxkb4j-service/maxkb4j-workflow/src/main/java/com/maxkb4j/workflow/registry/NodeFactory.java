package com.maxkb4j.workflow.registry;

import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.nodes.WorkflowNode;

import java.util.Set;
import java.util.function.BiFunction;

/**
 * 节点工厂：把图上的节点定义变成可执行的节点实例。
 *
 * <p>节点实例每次派发都新建，因此节点类本身不能是 Spring 单例。
 * 依赖注入在工厂这一层完成——工厂是 Spring Bean，持有服务依赖，
 * 构造节点时通过构造器传进去。这等价于 Python 版
 * {@code get_node_class(type, workflow_type)(node, manage, get_params)}。</p>
 */
public interface NodeFactory {

    /**
     * 创建节点实例。
     */
    WorkflowNode create(LfNode definition, NodeScope scope);

    /**
     * 本工厂负责的节点类型。
     */
    Set<NodeType> types();

    /**
     * 由节点构造器引用构造工厂。
     */
    static NodeFactory of(NodeType type, BiFunction<LfNode, NodeScope, WorkflowNode> creator) {
        return of(Set.of(type), creator);
    }

    /**
     * 由节点构造器引用构造负责多个节点类型的工厂。
     */
    static NodeFactory of(Set<NodeType> types, BiFunction<LfNode, NodeScope, WorkflowNode> creator) {
        return new NodeFactory() {
            @Override
            public WorkflowNode create(LfNode definition, NodeScope scope) {
                return creator.apply(definition, scope);
            }

            @Override
            public Set<NodeType> types() {
                return types;
            }
        };
    }
}
