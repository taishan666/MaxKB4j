package com.maxkb4j.workflow.form;

import com.maxkb4j.model.form.SingleSelectField;

import java.util.Map;

public class RadioCardField extends SingleSelectField {

    public RadioCardField(String labelName, String field, Map<String, Object> options) {
        super(labelName, field, "", options, null);
        super.setInput_type("RadioCard");
    }
}
