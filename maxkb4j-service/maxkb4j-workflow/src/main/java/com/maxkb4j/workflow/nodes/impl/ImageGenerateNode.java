package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import dev.langchain4j.data.image.Image;
import dev.langchain4j.model.image.ImageModel;
import dev.langchain4j.model.output.Response;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

/**
 * 图片生成节点：按提示词调用文生图模型。
 */
@Slf4j
public class ImageGenerateNode extends WorkflowNode {

    /** 单次生成的图片张数在模型参数里的键。 */
    private static final String N = "n";
    /** 反向提示词在模型参数里的键。 */
    private static final String NEGATIVE_PROMPT = NodeField.NEGATIVE_PROMPT;

    private final IModelProviderApi modelProviderApi;

    public ImageGenerateNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        String prompt = scope().renderPrompt(params.getPrompt());

        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        JSONObject modelParamsSetting = modelConfig.getModelParamsSetting();
        if (modelParamsSetting != null) {
            modelParamsSetting.put(NEGATIVE_PROMPT, params.getNegativePrompt());
        }
        ImageModel imageModel = modelProviderApi.buildImageModel(modelConfig.getModelId(), modelParamsSetting);

        int count = modelParamsSetting == null ? 1 : modelParamsSetting.getIntValue(N);
        Response<List<Image>> response = imageModel.generate(prompt, count == 0 ? 1 : count);
        // 模型可能返回 null 内容，兜底为空列表避免遍历 NPE
        List<Image> images = response.content() == null ? List.of() : response.content();

        List<String> answerTexts = new ArrayList<>();
        List<String> imageUrls = new ArrayList<>();
        for (Image image : images) {
            if (image == null || image.url() == null) {
                log.warn("图片生成结果缺少地址，跳过");
                continue;
            }
            String url = image.url().toString();
            answerTexts.add("![" + prompt + "](" + url + ")");
            imageUrls.add(url);
        }

        String answer = String.join(" ", answerTexts);
        detail().put(NodeField.QUESTION, prompt);
        if (Boolean.TRUE.equals(params.getIsResult())) {
            detail().put(NodeField.ANSWER, answer);
        }

        scope().write(NodeField.ANSWER, answer);
        scope().write(NodeField.IMAGE, imageUrls);
    }

    /**
     * 图片生成节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private String prompt;
        private String negativePrompt;
        private Integer dialogueNumber;
        private String dialogueType;
        private JSONObject modelParamsSetting;
        private List<String> imageList;
        private Boolean isResult;
    }
}
