package com.maxkb4j.application.pipeline.step.resetproblemstep;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.application.pipeline.AbsStep;
import com.maxkb4j.application.pipeline.PipelineManage;
import com.maxkb4j.application.vo.ApplicationVO;
import dev.langchain4j.data.message.ChatMessage;

import java.util.List;

public abstract class AbsResetProblemStep extends AbsStep {

    @Override
    protected void _run(PipelineManage manage) {
        ApplicationVO application = manage.application;
        String modelId = application.getModelId();
        JSONObject modelParams = application.getModelParamsSetting();
        String question = manage.chatParams.getMessage().getContent();
        List<ChatMessage> chatMemory = manage.getHistoryMessages(application.getDialogueNumber());
        String paddingProblemText = execute(modelId, modelParams, question, chatMemory, manage);
        manage.context.put("paddingProblemText", paddingProblemText);
    }


    protected abstract String execute(String modelId, JSONObject modelParams, String question, List<ChatMessage> chatMemory, PipelineManage manage);
}
