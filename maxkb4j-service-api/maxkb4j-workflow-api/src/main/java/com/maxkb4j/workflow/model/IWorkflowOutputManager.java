package com.maxkb4j.workflow.model;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;

/**
 * 工作流输出（契约层）。
 *
 * <p>内容块的实时推送由引擎内部回调完成，不经由本接口；
 * 本接口只提供执行结束后的结果汇总。</p>
 */
public interface IWorkflowOutputManager {

    /**
     * 工作流运行过程中输出的内容块：同 id 同类型的流式分片合并为一条，
     * 按首次输出顺序排列，只保留状态为 SUCCESS 的块。
     */
    JSONArray messages(String chatId, String chatRecordId);

    /**
     * 工作流运行后各节点的运行时详情，以运行时节点 id 为键。
     */
    JSONArray runtimeDetails();

    /**
     * 变量上下文快照，含已结束节点表。
     *
     * <p>表单暂停时调用方据此持久化，续跑时再传回引擎恢复，
     * 使上游节点的输出变量与汇聚状态得以延续。</p>
     */
    JSONObject contextSnapshot();
}
