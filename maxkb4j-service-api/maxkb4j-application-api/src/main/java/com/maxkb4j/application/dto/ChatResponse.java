package com.maxkb4j.application.dto;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.Data;

@Data
public class ChatResponse {

    private JSONArray messages;
    private JSONArray runDetails;
    /**
     * 工作流变量上下文快照：表单暂停时由调用方持久化到对话记录，续跑时读回交给引擎恢复。
     */
    private JSONObject workflowContext;


    public ChatResponse() {
        this.workflowContext=new JSONObject();
        this.messages = new JSONArray();
        this.runDetails = new JSONArray();
    }

    public ChatResponse(JSONObject workflowContext,JSONArray messages, JSONArray runDetails) {
        this.workflowContext = workflowContext;
        this.messages = messages;
        this.runDetails = runDetails;
    }

    /**
     * 获取消息Token总数
     */
    public Integer getMessageTokens() {
        return sumIntField("messageTokens");
    }

    /**
     * 获取回答Token总数
     */
    public Integer getAnswerTokens() {
        return sumIntField("answerTokens");
    }

    public JSONObject getChatVariable(){
        if (workflowContext != null&&workflowContext.containsKey("chat")) {
            return workflowContext.getJSONObject("chat");
        }
        return new JSONObject();
    }

    public float getRunTime() {
        if (runDetails == null) {
            return 0f; // 返回 0f
        }
        String fieldName = "runTime";

        // 内部依然用 double 累加保证精度，最后强转为 float
        double sum = runDetails.stream()
                .mapToDouble(row -> ((JSONObject) row).getDoubleValue(fieldName))
                .sum();

        return (float) sum;
    }

    public String getAnswer() {
        return "";
    }



    /**
     * 通用Token求和方法，消除重复的Stream处理逻辑
     */
    private int sumIntField(String fieldName) {
        if (runDetails == null) {
            return 0;
        }
        return runDetails.stream()
                .map(row -> (JSONObject) row)
                .filter(row -> row.containsKey(fieldName) && row.get(fieldName) != null)
                .mapToInt(row -> row.getIntValue(fieldName))
                .sum();
    }


}