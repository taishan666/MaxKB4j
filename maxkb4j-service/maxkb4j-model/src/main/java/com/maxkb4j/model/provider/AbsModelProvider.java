package com.maxkb4j.model.provider;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.core.assistant.Assistant;
import com.maxkb4j.common.util.MD5Util;
import com.maxkb4j.model.base.STTModel;
import com.maxkb4j.model.base.TTSModel;
import com.maxkb4j.model.cache.DynamicModelListCache;
import com.maxkb4j.model.consts.ModelConstants;
import com.maxkb4j.model.integration.chat.OpenAiChatModelParams;
import com.maxkb4j.model.integration.credential.ModelCredentialForm;
import com.maxkb4j.model.integration.image.ImageModelParams;
import com.maxkb4j.model.entity.ModelCredential;
import com.maxkb4j.model.enums.ModelType;
import com.maxkb4j.model.form.BaseField;
import com.maxkb4j.model.props.ModelHttpProperties;
import com.maxkb4j.model.vo.ModelInfo;
import dev.langchain4j.http.client.HttpClientBuilder;
import dev.langchain4j.http.client.jdk.JdkHttpClient;
import dev.langchain4j.http.client.jdk.JdkHttpClientBuilder;
import dev.langchain4j.http.client.spring.restclient.SpringRestClient;
import dev.langchain4j.http.client.spring.restclient.SpringRestClientBuilder;
import dev.langchain4j.model.ModelDisabledException;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.DisabledChatModel;
import dev.langchain4j.model.chat.DisabledStreamingChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.DisabledEmbeddingModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.image.DisabledImageModel;
import dev.langchain4j.model.image.ImageModel;
import dev.langchain4j.model.scoring.ScoringModel;
import dev.langchain4j.service.AiServices;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.task.VirtualThreadTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import reactor.core.publisher.Flux;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Abstract base class for model providers
 * Defines the contract for all model providers in the system
 */
@Slf4j
public abstract class AbsModelProvider {

    private static final long DEFAULT_CONNECT_TIMEOUT = 60_000;
    private static final long DEFAULT_READ_TIMEOUT = 1_800_000;

    /**
     * 实时查询官方模型列表的超时时间（秒）。
     */
    private static final int DYNAMIC_MODEL_LIST_TIMEOUT_SECONDS = 15;

    private static final HttpClient DYNAMIC_MODEL_LIST_HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(DYNAMIC_MODEL_LIST_TIMEOUT_SECONDS))
            .build();

    @Autowired(required = false)
    private ModelHttpProperties modelHttpProperties;

    @Autowired(required = false)
    private DynamicModelListCache dynamicModelListCache;

    private SpringRestClientBuilder springRestClientBuilder;
    private JdkHttpClientBuilder jdkHttpClientBuilder;

    /**
     * 构建带超时配置的请求工厂。
     * <p>
     * 超时可通过配置 {@code model.http.connect-timeout / read-timeout} 调整，设为 0 表示不限制。
     * 注意 readTimeout 是流式响应中两次数据之间的最大等待间隔，思考/推理类模型在
     * 生成前可能长时间不返回任何 SSE 数据，该值过小会触发 Read timed out。
     */
    protected ClientHttpRequestFactory createRequestFactory() {
        HttpComponentsClientHttpRequestFactory requestFactory = new HttpComponentsClientHttpRequestFactory();
        long connectTimeout = modelHttpProperties != null
                ? modelHttpProperties.getConnectTimeout() : DEFAULT_CONNECT_TIMEOUT;
        long readTimeout = modelHttpProperties != null
                ? modelHttpProperties.getReadTimeout() : DEFAULT_READ_TIMEOUT;
        if (connectTimeout > 0) {
            requestFactory.setConnectTimeout((int) connectTimeout);
        }
        if (readTimeout > 0) {
            requestFactory.setReadTimeout((int) readTimeout);
        }
        return requestFactory;
    }

    protected synchronized HttpClientBuilder getSpringRestBuilder() {
        if (springRestClientBuilder == null) {
            RestClient.Builder restClientBuilder = RestClient.builder()
                    .requestFactory(createRequestFactory())
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE + ModelConstants.Http.CHARSET_UTF_8)
                    .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
            this.springRestClientBuilder = SpringRestClient.builder()
                    .restClientBuilder(restClientBuilder)
                    .streamingRequestExecutor(new VirtualThreadTaskExecutor());
        }
        return springRestClientBuilder;
    }

    protected synchronized HttpClientBuilder getJdkHttpClientBuilder() {
        if (jdkHttpClientBuilder == null) {
            long connectTimeout = modelHttpProperties != null
                    ? modelHttpProperties.getConnectTimeout() : DEFAULT_CONNECT_TIMEOUT;
            long readTimeout = modelHttpProperties != null
                    ? modelHttpProperties.getReadTimeout() : DEFAULT_READ_TIMEOUT;
            this.jdkHttpClientBuilder = JdkHttpClient.builder()
                    .connectTimeout(Duration.ofSeconds(connectTimeout))
                    .readTimeout(Duration.ofSeconds(readTimeout));
        }
        return jdkHttpClientBuilder;
    }




    /**
     * Gets double value from params with null safety
     *
     * @param params the params JSONObject
     * @param key    the key to lookup
     * @return the double value or null if not present
     */
    protected Double getDoubleParam(JSONObject params, String key) {
        return Optional.ofNullable(params).map(p -> p.getDouble(key)).orElse(null);
    }

    /**
     * Gets integer value from params with null safety
     *
     * @param params the params JSONObject
     * @param key    the key to lookup
     * @return the integer value or null if not present
     */
    protected Integer getIntParam(JSONObject params, String key) {
        return Optional.ofNullable(params).map(p -> p.getInteger(key)).orElse(null);
    }

    /**
     * Gets string value from params with null safety
     *
     * @param params the params JSONObject
     * @param key    the key to lookup
     * @return the string value or null if not present
     */
    protected String getStringParam(JSONObject params, String key) {
        return Optional.ofNullable(params).map(p -> p.getString(key)).orElse(null);
    }

    /**
     * Gets boolean value from params with null safety
     *
     * @param params the params JSONObject
     * @param key    the key to lookup
     * @return the boolean value or null if not present
     */
    protected Boolean getBooleanParam(JSONObject params, String key) {
        return Optional.ofNullable(params).map(p -> p.getBoolean(key)).orElse(false);
    }


    /**
     * Checks if the provider supports a specific model type
     *
     * @param modelType the model type to check
     * @return true if supported, false otherwise
     */
    public boolean isSupport(ModelType modelType) {
        return getModelList().stream().anyMatch(e -> e.getModelType().equals(modelType));
    }

    /**
     * Gets model info for a specific model type and name
     *
     * @param modelType the model type
     * @param modelName the model name
     * @return the model info or null if not found
     */
    public ModelInfo getModelInfo(ModelType modelType, String modelName) {
        return getModelList().stream()
                .filter(modelInfo ->
                        modelInfo.getModelType().equals(modelType) &&
                                modelInfo.getName().equals(modelName))
                .findFirst()
                .orElse(null);
    }

    /**
     * Gets the model credential form configuration
     *
     * @return the credential form configuration
     */
    public ModelCredentialForm getModelCredential() {
        return new ModelCredentialForm(false, true);
    }

    /**
     * Gets the list of available models for this provider
     *
     * @return list of model info
     */
    public abstract List<ModelInfo> getModelList();

    /**
     * 按模型类型获取模型列表：携带凭证时优先实时查询官方模型列表。
     *
     * @param modelType             模型类型，不能为空
     * @param credential            凭证，为空时直接返回内置列表
     * @param allowBuiltinFallback  实时列表为空时是否回退内置列表；false 时返回空列表，由调用方继续走缓存/兜底
     * @return 模型列表
     */
    public List<ModelInfo> getModelList(ModelType modelType, ModelCredential credential, boolean allowBuiltinFallback) {
        if (modelType == null) {
            throw new IllegalArgumentException("Model type cannot be empty");
        }
        List<ModelInfo> builtinList = getModelList().stream()
                .filter(modelInfo -> modelType.equals(modelInfo.getModelType()))
                .toList();
        if (!hasCredential(credential)) {
            return builtinList;
        }
        List<ModelInfo> dynamicList = getDynamicModelList(credential);
        if (dynamicList != null) {
            List<ModelInfo> dynamicOfType = dynamicList.stream()
                    .filter(modelInfo -> modelType.equals(modelInfo.getModelType()))
                    .toList();
            if (!dynamicOfType.isEmpty() || !allowBuiltinFallback) {
                return dynamicOfType;
            }
        } else if (!allowBuiltinFallback) {
            return List.of();
        }
        return builtinList;
    }

    /**
     * 凭证中是否填写了任意有效值。
     */
    public boolean hasCredential(ModelCredential credential) {
        return credential != null && (StringUtils.isNotBlank(credential.getApiKey())
                || StringUtils.isNotBlank(credential.getBaseUrl())
                || StringUtils.isNotBlank(credential.getModelPath())
                || StringUtils.isNotBlank(credential.getTokenizerPath()));
    }

    // ---------- 动态（实时）模型列表框架 ----------
    // 约定：未提供凭证时使用内置 getModelList()；提供凭证时按 OpenAI 兼容协议
    // GET {baseUrl}/models 实时查询官方列表，供应商可按官方 API 覆写。

    /**
     * 实时查询官方模型列表；查询失败或为空时返回 null（由调用方回退内置列表）。
     */
    protected List<ModelInfo> getDynamicModelList(ModelCredential credential) {
        String cacheKey = dynamicCacheKey(credential);
        DynamicModelListCache cache = this.dynamicModelListCache;
        if (cache != null) {
            List<ModelInfo> cached = cache.get(cacheKey);
            if (cached != null) {
                return cached;
            }
            if (cache.isFailed(cacheKey)) {
                return null;
            }
        }
        List<ModelInfo> modelInfos = buildDynamicModelInfoList(fetchDynamicModelItems(credential));
        if (modelInfos == null || modelInfos.isEmpty()) {
            if (cache != null) {
                cache.markFailed(cacheKey);
            }
            return null;
        }
        if (cache != null) {
            cache.put(cacheKey, modelInfos);
        }
        return modelInfos;
    }

    /**
     * OpenAI 兼容协议实时获取模型条目（保留官方元数据，供判型使用）。
     */
    protected List<JSONObject> fetchDynamicModelItems(ModelCredential credential) {
        String apiKey = StringUtils.trimToEmpty(credential.getApiKey());
        String apiBase = StringUtils.trimToEmpty(credential.getBaseUrl());
        if (StringUtils.isBlank(apiBase)) {
            apiBase = StringUtils.trimToEmpty(getDynamicDefaultBaseUrl());
        }
        apiBase = apiBase.replaceAll("/+$", "");
        if (StringUtils.isBlank(apiBase)) {
            return List.of();
        }
        String lowerApiBase = apiBase.toLowerCase();
        // 仅允许 http/https，防止用户填入 file:/ftp: 等协议被服务端请求
        if (!lowerApiBase.startsWith("http://") && !lowerApiBase.startsWith("https://")) {
            return List.of();
        }
        List<String> candidates = new ArrayList<>(2);
        if (!apiBase.contains("/v1") && !apiBase.contains("/compatible-mode/")) {
            candidates.add(apiBase + "/v1/models");
        }
        candidates.add(apiBase + "/models");
        for (String url : candidates) {
            List<JSONObject> items = requestModelItems(url, apiKey);
            if (!items.isEmpty()) {
                return items;
            }
        }
        return List.of();
    }

    /**
     * 未在表单填写 API 地址时的默认列表查询地址（取内置凭证表单的默认值）。
     */
    protected String getDynamicDefaultBaseUrl() {
        return getModelCredential().toForm().stream()
                .filter(field -> ModelConstants.CredentialField.BASE_URL.equals(field.getField()))
                .map(BaseField::getDefault_value)
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(StringUtils::isNotBlank)
                .findFirst()
                .orElse(null);
    }

    /**
     * 动态条目 -> ModelInfo：内置已有的模型沿用原定义，其余按判型结果构建；
     * 供应商不支持的类型直接丢弃，视觉模型在无视觉实现时按 LLM 兜底。
     */
    protected List<ModelInfo> buildDynamicModelInfoList(List<JSONObject> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        Map<String, ModelInfo> builtinByName = new HashMap<>();
        Set<ModelType> supportedTypes = new HashSet<>();
        for (ModelInfo info : getModelList()) {
            builtinByName.putIfAbsent(info.getName(), info);
            supportedTypes.add(info.getModelType());
        }
        List<ModelInfo> modelInfos = new ArrayList<>();
        for (JSONObject item : items) {
            String modelId = item.getString("id");
            if (StringUtils.isBlank(modelId)) {
                continue;
            }
            ModelInfo builtin = builtinByName.get(modelId);
            if (builtin != null) {
                modelInfos.add(builtin);
                continue;
            }
            ModelType modelType = classifyDynamicItem(item, modelId);
            if (modelType == null) {
                continue;
            }
            if (!supportedTypes.contains(modelType)) {
                if (modelType == ModelType.VISION && supportedTypes.contains(ModelType.LLM)) {
                    modelType = ModelType.LLM;
                } else {
                    continue;
                }
            }
            modelInfos.add(new ModelInfo(modelId, "", modelType));
        }
        return modelInfos.isEmpty() ? null : modelInfos;
    }

    /**
     * 优先使用 /models 返回的 type，其次按结构化模态元数据，最后按模型 id 关键词判型。
     */
    protected ModelType classifyDynamicItem(JSONObject item, String modelId) {
        String type = StringUtils.lowerCase(StringUtils.trimToEmpty(item.getString("type")));
        switch (type) {
            case "embedding", "embeddings" -> {
                return ModelType.EMBEDDING;
            }
            case "rerank" -> {
                return ModelType.RERANKER;
            }
            case "text2image", "image2image" -> {
                return ModelType.TTI;
            }
            case "text2speech" -> {
                return ModelType.TTS;
            }
            case "speech2text" -> {
                return ModelType.STT;
            }
            default -> {
                // 继续按模态元数据判型
            }
        }
        JSONObject architecture = item.getJSONObject("architecture");
        JSONObject modalities = architecture != null ? architecture : item;
        Set<String> inputModalities = toLowerSet(modalities.get("input_modalities"));
        Set<String> outputModalities = toLowerSet(modalities.get("output_modalities"));
        if ("chat".equals(type)) {
            if (inputModalities.contains("image")) {
                return ModelType.VISION;
            }
            if (!inputModalities.isEmpty() || !outputModalities.isEmpty()) {
                return ModelType.LLM;
            }
        }
        if (outputModalities.contains("image")) {
            return ModelType.TTI;
        }
        if (outputModalities.contains("audio")) {
            return ModelType.TTS;
        }
        if (inputModalities.contains("audio")) {
            return ModelType.STT;
        }
        if (inputModalities.contains("image")) {
            return ModelType.VISION;
        }
        return classifyDynamicModelId(modelId);
    }

    /**
     * 按模型 id 关键词推断模型类型，无法识别时按 LLM 处理；平台不支持的类型返回 null（丢弃）。
     */
    protected ModelType classifyDynamicModelId(String modelId) {
        String id = StringUtils.lowerCase(StringUtils.defaultString(modelId));
        if (id.contains("embed")) {
            return ModelType.EMBEDDING;
        }
        if (id.contains("rerank")) {
            return ModelType.RERANKER;
        }
        // 智源 BGE 系列（bge-small/bge-m3/bge-large 等）为向量模型，
        // 放在 rerank 判断之后，避免 bge-reranker-* 被误判为向量模型
        if (id.contains("bge")) {
            return ModelType.EMBEDDING;
        }
        if (containsAny(id, "whisper", "asr", "transcribe", "paraformer")) {
            return ModelType.STT;
        }
        if (containsAny(id, "tts", "speech", "voice", "cosyvoice", "sambert")) {
            return ModelType.TTS;
        }
        if (containsAny(id, "dall-e", "flux", "stable-diffusion", "sdxl", "wanx", "wan2", "z-image", "qwen-image")) {
            return ModelType.TTI;
        }
        if (containsAny(id, "t2v", "i2v", "video", "sora")) {
            // 平台暂不支持视频生成类型，直接丢弃
            return null;
        }
        return ModelType.LLM;
    }

    private Set<String> toLowerSet(Object value) {
        Set<String> result = new HashSet<>();
        if (value instanceof JSONArray array) {
            for (Object item : array) {
                if (item != null) {
                    result.add(StringUtils.lowerCase(String.valueOf(item)));
                }
            }
        }
        return result;
    }

    private boolean containsAny(String value, String... keywords) {
        for (String keyword : keywords) {
            if (value.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private List<JSONObject> requestModelItems(String url, String apiKey) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(DYNAMIC_MODEL_LIST_TIMEOUT_SECONDS))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .GET()
                    .build();
            HttpResponse<String> response = DYNAMIC_MODEL_LIST_HTTP_CLIENT
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return List.of();
            }
            return parseModelItems(JSON.parse(response.body()));
        } catch (Exception e) {
            log.debug("实时查询模型列表失败: {}", url, e);
            return List.of();
        }
    }

    private List<JSONObject> parseModelItems(Object root) {
        Object items = root instanceof JSONObject jsonObject ? jsonObject.get("data") : root;
        if (items instanceof JSONObject jsonObject) {
            items = jsonObject.get("models");
        }
        if (!(items instanceof JSONArray array)) {
            return List.of();
        }
        List<JSONObject> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Object item : array) {
            JSONObject jsonObject;
            if (item instanceof JSONObject obj) {
                jsonObject = obj;
            } else if (item instanceof String modelId) {
                jsonObject = new JSONObject();
                jsonObject.put("id", modelId);
            } else {
                continue;
            }
            String modelId = jsonObject.getString("id");
            if (StringUtils.isBlank(modelId) || !seen.add(modelId)) {
                continue;
            }
            result.add(jsonObject);
        }
        return result;
    }

    /**
     * 动态列表缓存键：供应商实现类 + 凭证摘要（避免明文密钥进入缓存键）。
     */
    private String dynamicCacheKey(ModelCredential credential) {
        String raw = getClass().getName()
                + "|" + StringUtils.defaultString(credential.getBaseUrl())
                + "|" + StringUtils.defaultString(credential.getApiKey())
                + "|" + StringUtils.defaultString(credential.getModelPath())
                + "|" + StringUtils.defaultString(credential.getTokenizerPath());
        return MD5Util.encrypt(raw);
    }


    public void modelIsValid(String modelType, String modelName, ModelCredential credential, JSONObject params) {
        if (modelType != null) {
            if (ModelType.LLM.getKey().equals(modelType) || ModelType.VISION.getKey().equals(modelType)) {
                StreamingChatModel model = buildStreamingChatModel(modelName, credential, params);
                Assistant assistant = AiServices.create(Assistant.class, model);
                Flux<String> flux = assistant.chatFlux("only say ok");
                // 同步阻塞，异常才能在当前请求线程冒泡，被 GlobalExceptionHandler 捕获
                flux.blockLast();
            } else if (ModelType.EMBEDDING.getKey().equals(modelType)) {
                EmbeddingModel model = buildEmbeddingModel(modelName, credential, params);
                model.embed("ok");
            } else if (ModelType.RERANKER.getKey().equals(modelType)) {
                ScoringModel model = buildScoringModel(modelName, credential, params);
                model.score("ok", "ok");
            }
        }
    }


    /**
     * Builds a chat model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the chat model instance
     */
    public ChatModel buildChatModel(String modelName, ModelCredential credential, JSONObject params) {
        return new DisabledChatModel();
    }

    /**
     * Builds a streaming chat model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the streaming chat model instance
     */
    public StreamingChatModel buildStreamingChatModel(String modelName, ModelCredential credential, JSONObject params) {
        return new DisabledStreamingChatModel();
    }

    /**
     * Builds an embedding model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the embedding model instance
     */
    public EmbeddingModel buildEmbeddingModel(String modelName, ModelCredential credential, JSONObject params) {
        return new DisabledEmbeddingModel();
    }

    /**
     * Builds an image model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the image model instance
     */
    public ImageModel buildImageModel(String modelName, ModelCredential credential, JSONObject params) {
        return new DisabledImageModel();
    }

    /**
     * Builds a scoring model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the scoring model instance
     */
    public ScoringModel buildScoringModel(String modelName, ModelCredential credential, JSONObject params) {
        throw new ModelDisabledException("ScoringModel is disabled");
    }

    /**
     * Builds an STT (speech-to-text) model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the STT model instance
     */
    public STTModel buildSTTModel(String modelName, ModelCredential credential, JSONObject params) {
        throw new ModelDisabledException("STTModel is disabled");
    }

    /**
     * Builds a TTS (text-to-speech) model instance
     *
     * @param modelName  the model name
     * @param credential the model credentials
     * @param params     additional parameters
     * @return the TTS model instance
     */
    public TTSModel buildTTSModel(String modelName, ModelCredential credential, JSONObject params) {
        throw new ModelDisabledException("TTSModel is disabled");
    }

    public List<BaseField> getModelParamsForm(String modelType) {
        if (modelType != null) {
            if (ModelType.LLM.getKey().equals(modelType) || ModelType.VISION.getKey().equals(modelType)) {
                return getChatModelParamsForm();
            } else if (ModelType.EMBEDDING.getKey().equals(modelType)) {
                return getEmbeddingModelParamsForm();
            } else if (ModelType.TTI.getKey().equals(modelType)) {
                return getImageModelParamsForm();
            }
        }
        return List.of();
    }

    protected List<BaseField> getChatModelParamsForm() {
        return new OpenAiChatModelParams().toForm();
    }

    protected List<BaseField> getEmbeddingModelParamsForm() {
        return List.of();
    }

    protected List<BaseField> getImageModelParamsForm() {
        return new ImageModelParams().toForm();
    }

}
