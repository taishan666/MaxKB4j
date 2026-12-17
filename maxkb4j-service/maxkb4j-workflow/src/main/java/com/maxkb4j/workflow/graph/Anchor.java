package com.maxkb4j.workflow.graph;

import com.maxkb4j.workflow.logic.LfEdge;

import java.util.Objects;

/**
 * 节点出边锚点，对应 Python 版 {@code INode.anchor()}。
 *
 * <p>锚点字符串是连线路由的唯一依据，格式与 LogicFlow 的 {@code sourceAnchorId} 一致：</p>
 * <ul>
 *   <li>成功出口：{@code {nodeId}_right}</li>
 *   <li>异常出口：{@code {nodeId}_exception_right}</li>
 *   <li>分支出口：{@code {nodeId}_{branchId}_right}</li>
 * </ul>
 */
public record Anchor(String value) {

    public Anchor {
        Objects.requireNonNull(value, "anchor value must not be null");
    }

    public static Anchor success(String nodeId) {
        return new Anchor(nodeId + "_right");
    }

    public static Anchor fail(String nodeId) {
        return new Anchor(nodeId + "_exception_right");
    }

    public static Anchor branch(String nodeId, String branchId) {
        return new Anchor(nodeId + "_" + branchId + "_right");
    }

    /**
     * 判断一条出边是否从本锚点发出。
     */
    public boolean matches(LfEdge edge) {
        return edge != null && value.equals(edge.getSourceAnchorId());
    }
}
