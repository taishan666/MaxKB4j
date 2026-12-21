package com.maxkb4j.workflow.message;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.workflow.consts.WorkflowConstants.FormField;

import com.maxkb4j.workflow.enums.NodeStatus;

import java.util.List;
import java.util.Map;

/**
 * 表单内容块：首次执行时用于展示表单，提交后用于回显已提交状态。
 *
 * <p>两种情况都会输出：提交后的回显块与首次的块共用同一个 {@code id}，
 * 前端据此把原表单更新为已提交，避免刷新后又显示成未提交而被重复提交。</p>
 */
public final class FormContent extends Content {

    private final List<Map<String, Object>> formFieldList;
    private final String formContentFormat;
    private final boolean submitted;
    private final Map<String, Object> formData;

    public FormContent(String id, List<Map<String, Object>> formFieldList, String formContentFormat,
                       boolean submitted, NodeStatus status, NodeInfo nodeInfo, ContentPosition position,
                       Map<String, Object> formData) {
        super(id, ContentType.FORM, status, nodeInfo, position);
        this.formFieldList = formFieldList == null ? List.of() : formFieldList;
        this.formContentFormat = formContentFormat;
        this.submitted = submitted;
        this.formData = formData == null ? Map.of() : formData;
    }

    public List<Map<String, Object>> formFieldList() {
        return formFieldList;
    }

    public String formContentFormat() {
        return formContentFormat;
    }

    public boolean submitted() {
        return submitted;
    }

    public Map<String, Object> formData() {
        return formData;
    }

    @Override
    protected void writeOwnFields(Map<String, Object> target) {
        target.put(FormField.FORM_FIELD_LIST, formFieldList);
        target.put(FormField.FORM_CONTENT_FORMAT, formContentFormat);
        target.put(FormField.IS_SUBMIT, submitted);
        target.put(FormField.FORM_DATA, formData);
    }
}
