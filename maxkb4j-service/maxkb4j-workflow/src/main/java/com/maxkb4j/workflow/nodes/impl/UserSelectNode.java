package com.maxkb4j.workflow.nodes.impl;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.model.form.RadioCardField;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Position;
import com.maxkb4j.workflow.message.TextContent;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户选择节点：展示选项卡片，用户选中后沿对应分支继续。
 *
 * <p>未选择时以 FORM 信号收口挂起；已选择时按 {@code {nodeId}_{branchId}_right}
 * 锚点派发到选中分支。</p>
 */
public class UserSelectNode extends WorkflowNode {

    /** 卡片选择渲染标签，前端据此解析出交互组件。 */
    private static final String CARD_SELECTION_RENDER_TAG = "card_selection_render";
    /** 表单数据中承载选中分支 id 的键。 */
    private static final String SELECT_CARD = "select-card";

    public UserSelectNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        JSONObject formData = params.getFormData();
        List<Branch> branches = params.getBranch() == null ? List.of() : params.getBranch();
        boolean submitted = formData != null;

        if (submitted) {
            String branchId = formData.getString(SELECT_CARD);
            String branchName = branches.stream()
                    .filter(branch -> branch.getId().equals(branchId))
                    .map(Branch::getOption)
                    .findFirst()
                    .orElse("");

            scope().write("is_submit", true);
            scope().write("form_data", formData);
            scope().write("branch_id", branchId);
            scope().write("branch_name", branchName);
            detail().put("form_data", formData);
            detail().put("branch_id", branchId);
            detail().put("branch_name", branchName);
            detail().put("is_submit", true);
            detail().put("chatRecordId", scope().parameter("chat_record_id"));

            complete(NodeStatus.SUCCESS, List.of(branchAnchor(branchId)), null, Signal.NONE);
            return;
        }

        Map<String, Object> options = new LinkedHashMap<>();
        for (Branch branch : branches) {
            options.put(branch.getOption(), branch.getId());
        }
        String labelName = scope().renderPrompt(params.getLabelName());
        List<RadioCardField> formFieldList = List.of(new RadioCardField(labelName, SELECT_CARD, options));

        JSONObject formSetting = new JSONObject();
        formSetting.put("form_field_list", formFieldList);
        String answer = "<" + CARD_SELECTION_RENDER_TAG + ">" + formSetting + "</" + CARD_SELECTION_RENDER_TAG + ">";

        scope().write("form_field_list", formFieldList);
        scope().write("is_submit", false);
        detail().put("answer", answer);
        detail().put("is_submit", false);
        detail().put("chatRecordId", scope().parameter("chat_record_id"));
        emit(new TextContent(id(), answer, NodeStatus.SUCCESS, nodeInfo(), Position.of(id())));

        complete(NodeStatus.SUCCESS, null, null, Signal.FORM);
    }

    /**
     * 用户选择节点参数。
     */
    @Data
    public static class Params {
        private JSONObject formData;
        private List<Branch> branch;
        private String labelName;
    }

    /**
     * 一个可选项。
     */
    @Data
    public static class Branch {
        private String id;
        private String option;
    }
}
