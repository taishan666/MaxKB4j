package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.model.base.STTModel;
import com.maxkb4j.model.service.IModelProviderService;
import com.maxkb4j.oss.service.IOssService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 语音转文字节点：把引用的音频文件逐个识别成文本。
 */
public class SpeechToTextNode extends WorkflowNode {

    private final IModelProviderService modelFactory;
    private final IOssService ossService;

    public SpeechToTextNode(LfNode definition, NodeScope scope,
                            IModelProviderService modelFactory, IOssService ossService) {
        super(definition, scope);
        this.modelFactory = modelFactory;
        this.ossService = ossService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        STTModel sttModel = modelFactory.buildSTTModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        List<OssFile> audioFiles = ossFiles(scope().resolve(params.getAudioList()));
        List<String> answerTexts = new ArrayList<>();
        List<String> contents = new ArrayList<>();

        for (OssFile file : audioFiles) {
            byte[] data = ossService.getBytes(file.getFileId());
            String suffix = file.getName().substring(file.getName().lastIndexOf(".") + 1);
            String text = sttModel.speechToText(data, suffix);
            answerTexts.add(text);
            contents.add("### " + file.getName() + "\n" + text);
        }

        String answer = String.join("\n", answerTexts);
        detail().put(NodeField.CONTENT, contents);
        detail().put(NodeField.AUDIO_LIST, audioFiles);
        if (Boolean.TRUE.equals(params.getIsResult())) {
            detail().put(NodeField.ANSWER, answer);
        }

        scope().write(NodeField.RESULT, answer);
    }

    private List<OssFile> ossFiles(Object resolved) {
        if (!(resolved instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(OssFile.class::isInstance).map(OssFile.class::cast).toList();
    }

    /**
     * 语音转文字节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String sttModelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private JSONObject modelParamsSetting;
        private List<String> audioList;
        private Boolean isResult;

        @Override
        public String getModelId() {
            return sttModelId;
        }
    }
}
