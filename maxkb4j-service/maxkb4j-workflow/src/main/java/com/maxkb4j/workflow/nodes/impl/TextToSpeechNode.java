package com.maxkb4j.workflow.nodes.impl;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.model.base.TTSModel;
import com.maxkb4j.model.service.IModelProviderService;
import com.maxkb4j.oss.service.IOssService;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import lombok.Data;

import java.util.List;
import java.util.UUID;

import static com.maxkb4j.workflow.consts.WorkflowConstants.MessageCode;

/**
 * 文字转语音节点：把引用内容合成音频并上传到对象存储。
 */
public class TextToSpeechNode extends WorkflowNode {

    /** 生成音频的文件名前缀。 */
    private static final String AUDIO_PREFIX = "generated_audio_";
    /** 生成音频的文件扩展名。 */
    private static final String AUDIO_SUFFIX = ".mp3";

    private final IOssService ossService;
    private final IModelProviderService modelFactory;

    public TextToSpeechNode(LfNode definition, NodeScope scope,
                            IOssService ossService, IModelProviderService modelFactory) {
        super(definition, scope);
        this.ossService = ossService;
        this.modelFactory = modelFactory;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        TTSModel ttsModel = modelFactory.buildTTSModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        Object content = scope().resolve(params.getContentList());
        if (content == null) {
            // 引用未解析（上游被跳过或配置错误）时给出可读错误而非 NPE
            throw new ApiException(MessageCode.REFERENCE_NOT_RESOLVED, params.getContentList());
        }

        byte[] audioData = ttsModel.textToSpeech(content.toString());
        OssFile ossFile = ossService.uploadFile(
                AUDIO_PREFIX + UUID.randomUUID() + AUDIO_SUFFIX, audioData);

        detail().put("content", content);
        if (Boolean.TRUE.equals(params.getIsResult())) {
            detail().put("answer", "<audio src=\"" + ossFile.getUrl()
                    + "\" controls style=\"width: 300px; height: 43px\"></audio>");
        }

        scope().write("result", List.of(ossFile));
    }

    /**
     * 文字转语音节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String ttsModelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private List<String> contentList;
        private JSONObject modelParamsSetting;
        private Boolean isResult;

        @Override
        public String getModelId() {
            return ttsModelId;
        }
    }
}
