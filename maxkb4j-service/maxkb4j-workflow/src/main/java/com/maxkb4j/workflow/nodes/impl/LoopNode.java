package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.consts.WorkflowConstants.LoopField;
import com.maxkb4j.workflow.consts.WorkflowConstants.CommonField;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.execution.Execution;
import com.maxkb4j.workflow.execution.ExecutionCallback;
import com.maxkb4j.workflow.graph.WorkflowGraph;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.registry.NodeRegistry;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 循环节点：把循环体当作<b>独立的子执行</b>逐轮运行。
 *
 * <p>每轮新建一个 {@link Execution}，其上下文以父上下文为父层、只拥有循环体内的节点。
 * 由此得到三个性质：</p>
 * <ul>
 *   <li>循环体内的 BREAK/CONTINUE/FORM 只写进子执行的信号域，不会污染父工作流；</li>
 *   <li>循环变量写入 {@code loop} 作用域时自动落到父层，各轮共享；</li>
 *   <li>循环体节点变量不会泄漏到父工作流。</li>
 * </ul>
 *
 * <p>完成时机由各轮子执行驱动，因此覆写 {@link #doRun()} 而不是在 {@code execute()} 里收口。</p>
 */
public class LoopNode extends WorkflowNode {

    /** 无限循环的轮数上限，防止配置错误导致无限执行。 */
    private static final int MAX_LOOP_COUNT = 1000;
    /** 数组遍历模式。 */
    private static final String LOOP_TYPE_ARRAY = LoopField.LOOP_TYPE_ARRAY;
    /** 无限循环模式。 */
    private static final String LOOP_TYPE_INFINITE = LoopField.LOOP_TYPE_INFINITE;
    /** 循环体起始节点 id。 */
    private static final String LOOP_START_NODE_ID = NodeType.LOOP_START.getKey();
    /** 单轮子执行的超时时间。 */
    private static final long ITERATION_TIMEOUT_MINUTES = 30;
    /** 执行参数中暂停位置的键。 */
    private static final String POSITION_PARAM = ParamField.POSITION;
    /** 执行参数中内容块 id 的键。 */
    private static final String CHUNK_ID_PARAM = "chunk_id";

    private final NodeRegistry registry;

    public LoopNode(LfNode definition, NodeScope scope, NodeRegistry registry) {
        super(definition, scope);
        this.registry = registry;
    }

    @Override
    protected void doRun() {
        emitProgress();
        Params params = scope().params(Params.class);
        List<Object> items = resolveItems(params);

        // 断点续跑：位置指向本节点时，从暂停的那一轮继续，并把子位置下传给循环体
        ContentPosition position = positionParam();
        boolean resuming = position != null && id().equals(position.getId());
        int startIndex = resuming && position.getIndex() != null ? position.getIndex() : 0;
        ContentPosition childPosition = resuming ? position.getChildren() : null;

        List<List<Map<String, Object>>> iterationDetails = new ArrayList<>();
        int index = startIndex;
        Object item = null;

        for (; index < items.size(); index++) {
            item = items.get(index);
            if (isCancelled()) {
                complete(NodeStatus.CANCELLED, null, null, null);
                return;
            }

            Iteration outcome = runIteration(params.getLoopBody(), index, item,
                    index == startIndex ? childPosition : null);
            iterationDetails.add(outcome.details());

            if (outcome.signal() == Signal.CANCELLED || isCancelled()) {
                complete(NodeStatus.CANCELLED, null, null, null);
                return;
            }
            if (outcome.signal() == Signal.BREAK) {
                break;
            }
            if (outcome.signal() == Signal.FORM) {
                // 循环体命中表单：向上传播暂停，等用户提交后按 position 恢复到本轮
                writeLoopState(index, item, outcome.contextSnapshot(), iterationDetails, startIndex);
                complete(NodeStatus.SUCCESS, null, null, Signal.FORM);
                return;
            }
            if (outcome.error() != null) {
                scope().write(CommonField.ERROR_MESSAGE, String.valueOf(outcome.error().getMessage()));
                complete(NodeStatus.FAIL, null, outcome.error(), null);
                return;
            }
            // CONTINUE 与正常结束都进入下一轮
        }

        writeLoopState(Math.min(index, Math.max(items.size() - 1, 0)), item, null, iterationDetails, startIndex);
        complete(NodeStatus.SUCCESS, null, null, null);
    }

    /**
     * 循环节点覆写了 {@link #doRun()}，完成时机由各轮子执行驱动，不会走到这里。
     */
    @Override
    protected void execute() {
        // 由 doRun() 接管
    }

    /**
     * 运行一轮循环体。
     *
     * @param childPosition 续跑时本轮的暂停位置；非续跑轮次为 null
     */
    private Iteration runIteration(JSONObject loopBody, int index, Object item, ContentPosition childPosition) {
        WorkflowGraph bodyGraph = WorkflowGraph.of(LogicFlow.newInstance(loopBody));
        WorkflowContext bodyContext = new WorkflowContext(bodyGraph.nodeIds(), scope().context());
        if (childPosition != null) {
            restoreLastContext(bodyContext);
        }

        Map<String, Object> parameters = new LinkedHashMap<>(scope().parameters());
        parameters.put("index", index);
        parameters.put(LoopField.ITEM, item);
        parameters.put(ParamField.POSITION, childPosition);
        if (childPosition == null) {
            // 非续跑轮次不能沿用上一轮的块 id，否则多轮表单的块会互相覆盖
            parameters.remove("chunk_id");
        }

        Throwable[] error = new Throwable[1];
        Execution body = Execution.create(bodyGraph, bodyContext, registry, new ExecutionCallback() {
            @Override
            public void onNext(Execution execution, Content content) {
                // 把子块的位置包一层，前端据此定位到「循环节点 → 第几轮 → 哪个节点」
                content.position(new ContentPosition(id(), index, content.position()));
                emit(content);
            }

            @Override
            public void onComplete(Execution execution, Throwable cause) {
                error[0] = cause;
            }
        }, parameters);

        body.run(startNodeId(bodyGraph, childPosition));
        body.await(ITERATION_TIMEOUT_MINUTES, TimeUnit.MINUTES);

        List<Map<String, Object>> details = new ArrayList<>(body.details());
        return new Iteration(body.signal(), error[0], details, bodyContext.snapshot());
    }

    /**
     * 恢复暂停时存下的循环体上下文：体内节点（如应用节点）的跨轮次变量只在子层，
     * 父层快照不含它们，续跑时不恢复就会整轮重跑。快照缺失时按全新一轮处理。
     */
    @SuppressWarnings("unchecked")
    private void restoreLastContext(WorkflowContext bodyContext) {
        Object lastContext = scope().read(CommonField.LAST_CONTEXT);
        if (lastContext instanceof Map<?, ?> snapshot) {
            bodyContext.restore((Map<String, Object>) snapshot);
        }
    }

    /**
     * 循环体起始节点：续跑时从暂停的节点继续，否则从循环开始节点起步。
     */
    private String startNodeId(WorkflowGraph bodyGraph, ContentPosition childPosition) {
        if (childPosition != null && childPosition.getId() != null && bodyGraph.contains(childPosition.getId())) {
            return childPosition.getId();
        }
        return bodyGraph.contains(LOOP_START_NODE_ID) ? LOOP_START_NODE_ID : NodeType.START.getKey();
    }

    private ContentPosition positionParam() {
        Object value = scope().parameter(POSITION_PARAM);
        return value instanceof ContentPosition position ? position : null;
    }

    /**
     * 按循环类型解析本轮要遍历的元素。
     */
    private List<Object> resolveItems(Params params) {
        if (LOOP_TYPE_ARRAY.equals(params.getLoopType())) {
            Object value = scope().resolve(params.getArray());
            return toList(value);
        }
        int count = LOOP_TYPE_INFINITE.equals(params.getLoopType())
                ? MAX_LOOP_COUNT
                : clamp(params.getNumber());
        List<Object> indices = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            indices.add(i);
        }
        return indices;
    }

    private int clamp(Integer number) {
        if (number == null) {
            return 0;
        }
        return Math.min(Math.max(number, 0), MAX_LOOP_COUNT);
    }

    @SuppressWarnings("unchecked")
    private List<Object> toList(Object value) {
        if (value == null || "".equals(value)) {
            return List.of();
        }
        if (value instanceof List<?> list) {
            return (List<Object>) list;
        }
        if (value instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                return JSON.parseArray(trimmed, Object.class);
            }
            return List.of(text);
        }
        return List.of(value);
    }

    /**
     * 把循环状态写进上下文与详情：下游用 {@code [循环节点id, 字段]} 引用。
     */
    private void writeLoopState(int index, Object item, Map<String, Object> lastContext,
                                List<List<Map<String, Object>>> iterationDetails, int startIndex) {
        scope().write("index", index);
        scope().write(LoopField.ITEM, item);
        // 循环变量在循环体内写入父层的 loop 作用域，这里再镜像到本节点作用域，
        // 使循环结束后的下游也能用 [循环节点id, 变量名] 引用
        scope().writeAll(scope().context().scope(WorkflowContext.LOOP));
        if (lastContext != null) {
            scope().write(CommonField.LAST_CONTEXT, lastContext);
        }

        detail().put(CommonField.CHILDREN, mergeChildren(iterationDetails, startIndex));
        detail().put(LoopField.CURRENT_INDEX, index);
        detail().put(LoopField.CURRENT_ITEM, item);
    }

    /**
     * 续跑时保留暂停前已完成的迭代详情，本轮新跑的迭代接在后面。
     * 没有上一轮详情（首次执行）时直接返回本轮结果。
     */
    private List<List<Map<String, Object>>> mergeChildren(List<List<Map<String, Object>>> current, int startIndex) {
        List<List<Map<String, Object>>> merged = new ArrayList<>();
        Map<String, Object> prior = priorDetail();
        Object priorChildren = prior == null ? null : prior.get(CommonField.CHILDREN);
        if (priorChildren instanceof List<?> children) {
            // 只保留续跑起点之前的迭代：起点那一轮会被本轮重跑并覆盖
            for (int i = 0; i < Math.min(startIndex, children.size()); i++) {
                if (children.get(i) instanceof List<?> iteration) {
                    merged.add(toDetailList(iteration));
                }
            }
        }
        merged.addAll(current);
        return merged;
    }

    private static List<Map<String, Object>> toDetailList(List<?> iteration) {
        List<Map<String, Object>> details = new ArrayList<>(iteration.size());
        for (Object item : iteration) {
            if (item instanceof Map<?, ?> detail) {
                @SuppressWarnings("unchecked")
                Map<String, Object> typed = (Map<String, Object>) detail;
                details.add(typed);
            }
        }
        return details;
    }

    /**
     * 一轮循环体的结果。
     */
    private record Iteration(Signal signal, Throwable error,
                             List<Map<String, Object>> details,
                             Map<String, Object> contextSnapshot) {
    }

    /**
     * 循环节点参数。
     */
    @Data
    public static class Params {
        private String loopType;
        private List<String> array;
        private Integer number;
        private JSONObject loopBody;
    }
}
