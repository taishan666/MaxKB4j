package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.consts.WorkflowConstants.UserSelectField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.form.RadioCardField;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.TextContent;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map;

/**
 * 用户选择节点：展示选项卡片，用户选中后沿对应分支继续。
 *
 * <p>未选择时以 FORM 信号收口挂起；已选择时按 {@code {nodeId}_{branchId}_right}
 * 锚点派发到选中分支。</p>
 */
public class UserSelectNode extends WorkflowNode {

    /** 卡片选择渲染标签，前端据此解析出交互组件。 */
    private static final String CARD_SELECTION_RENDER_TAG = FormField.CARD_SELECTION_RENDER_TAG;
    /** 表单数据中承载选中分支 id 的键。 */
    private static final String SELECT_CARD = UserSelectField.SELECT_CARD;
    /** 执行参数中暂停位置的键。 */
    private static final String POSITION_PARAM = ParamField.POSITION;
    /** 执行参数中表单数据的键。 */
    private static final String FORM_DATA_PARAM = FormField.FORM_DATA;

    public UserSelectNode(LfNode definition, NodeScope scope) {
        super(definition, scope);
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        List<Branch> branches = params.getBranch() == null ? List.of() : params.getBranch();

        // 前端回传的暂停位置指向本节点即为已选择
        ContentPosition position = positionParam();
        boolean isFormSubmit = position != null && id().equals(position.getId());
        JSONObject formData = isFormSubmit ? submittedFormData() : params.getFormData();
        boolean submitted = formData != null;

        if (submitted) {
            String branchId = formData.getString(SELECT_CARD);
            String branchName = branches.stream()
                    .filter(branch -> branch.getId().equals(branchId))
                    .map(Branch::getOption)
                    .findFirst()
                    .orElse("");

            scope().write(FormField.IS_SUBMIT, true);
            scope().write(FormField.FORM_DATA, formData);
            scope().write(NodeField.BRANCH_ID_SNAKE, branchId);
            scope().write(NodeField.BRANCH_NAME_SNAKE, branchName);
            detail().put(FormField.FORM_DATA, formData);
            detail().put(NodeField.BRANCH_ID_SNAKE, branchId);
            detail().put(NodeField.BRANCH_NAME_SNAKE, branchName);
            detail().put(FormField.IS_SUBMIT, true);
            detail().put(ChatField.CHAT_RECORD_ID, scope().parameter(ParamField.CHAT_RECORD_ID));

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
        formSetting.put(FormField.FORM_FIELD_LIST, formFieldList);
        String answer = "<" + CARD_SELECTION_RENDER_TAG + ">" + formSetting + "</" + CARD_SELECTION_RENDER_TAG + ">";

        scope().write(FormField.FORM_FIELD_LIST, formFieldList);
        scope().write(FormField.IS_SUBMIT, false);
        detail().put(NodeField.ANSWER, answer);
        detail().put(FormField.IS_SUBMIT, false);
        detail().put(ChatField.CHAT_RECORD_ID, scope().parameter(ParamField.CHAT_RECORD_ID));
        emit(new TextContent(id(), answer, NodeStatus.SUCCESS, nodeInfo(), ContentPosition.of(id())));

        complete(NodeStatus.SUCCESS, null, null, Signal.FORM);
    }

    private ContentPosition positionParam() {
        Object value = scope().parameter(POSITION_PARAM);
        return value instanceof ContentPosition position ? position : null;
    }

    /**
     * 续跑时前端提交的表单数据；缺失时返回空对象，视为已选择但未带数据。
     */
    @SuppressWarnings("unchecked")
    private JSONObject submittedFormData() {
        Object value = scope().parameter(FORM_DATA_PARAM);
        return value instanceof Map<?, ?> map
                ? new JSONObject((Map<String, Object>) map)
                : new JSONObject();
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
