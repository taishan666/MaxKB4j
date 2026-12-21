package com.maxkb4j.workflow.message;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.RuntimeDetailField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 输出内容块基类，对应 Python 版 {@code message.struct.content.Content}。
 *
 * <p>每个块带 {@code id}、类型、状态、所属节点与位置。流式场景下同一 {@code id} 的多个分片
 * 由聚合器合并成完整块；{@link #toMap()} 是对外序列化的唯一出口。</p>
 */
public abstract class Content {

    private final String id;
    private final ContentType type;
    private final NodeStatus status;
    private final NodeInfo nodeInfo;
    private ContentPosition position;

    protected Content(String id, ContentType type, NodeStatus status, NodeInfo nodeInfo, ContentPosition position) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.nodeInfo = nodeInfo;
        this.position = position;
    }

    public String id() {
        return id;
    }

    public ContentType type() {
        return type;
    }

    public NodeStatus status() {
        return status;
    }

    public NodeInfo nodeInfo() {
        return nodeInfo;
    }

    public ContentPosition position() {
        return position;
    }

    /**
     * 位置可被外层节点改写：循环节点与子应用节点会把子块的 position 包一层。
     */
    public void position(ContentPosition position) {
        this.position = position;
    }

    /**
     * 子类写入自身特有字段。
     */
    protected abstract void writeOwnFields(Map<String, Object> target);

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put(RuntimeDetailField.TYPE, type == null ? null : type.name());
        map.put(RuntimeDetailField.STATUS, status == null ? null : status.name());
        map.put(RuntimeDetailField.NODE_INFO, nodeInfo == null ? null : nodeInfo.toMap());
        map.put(ParamField.POSITION, position == null ? null : position.toMap());
        writeOwnFields(map);
        return map;
    }
}
