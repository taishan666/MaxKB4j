package com.maxkb4j.workflow.nodes.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatApi;
import com.maxkb4j.common.constant.MessageType;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ContentPosition;
import com.maxkb4j.common.domain.vo.MessageContent;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ParamField;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.*;
import com.maxkb4j.workflow.model.InputField;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 应用节点：把问题交给另一个应用处理，并转发其输出。
 *
 * <p>子应用通过应用服务调用，自带会话记录与持久化，本节点只负责：</p>
 * <ol>
 *   <li>组装子应用入参（问题、文件、表单数据、会话 id）；</li>
 *   <li>把子应用产出的内容块包一层位置后转发，并累积答案与推理内容；</li>
 *   <li>把子应用的表单暂停、取消与错误向上传播。</li>
 * </ol>
 *
 * <p>子应用会话 id 由「父会话 id + 子应用 id」确定性派生，表单续跑时才能命中原会话；
 * 子应用记录 id 由本节点预先生成并在启动子应用之前写入节点上下文，续跑时据此复用同一条记录并恢复其工作流快照。</p>
 */
@Slf4j
public class ApplicationNode extends WorkflowNode {

    /** 节点上下文中子应用对话记录 id 的键，续跑时据此复用同一条记录。 */
    private static final String SUB_CHAT_RECORD_ID_KEY = "sub_chat_record_id";
    /** 内容块类型字面量，与 {@code ContentType} 一一对应。 */
    private static final String TYPE_TEXT = "TEXT";
    private static final String TYPE_REASONING = "REASONING";
    private static final String TYPE_TOOL = "TOOL";
    private static final String TYPE_FORM = "FORM";
    /** 与 Python {@code uuid.NAMESPACE_DNS} 一致，子应用会话 id 的派生命名空间。 */
    private static final UUID NAMESPACE_DNS = UUID.fromString("6ba7b810-9dad-11d1-80b4-00c04fd430c8");

    private final IApplicationChatApi chatService;

    public ApplicationNode(LfNode definition, NodeScope scope, IApplicationChatApi chatService) {
        super(definition, scope);
        this.chatService = chatService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ChatParams parentParams = chatParams();
        ChatState parentState = chatState();
        if (parentParams == null || parentState == null) {
            scope().write(NodeField.RESULT, "");
            return;
        }

        String applicationId = params.getApplicationId();
        // 自引用守卫：子应用指向当前应用会让工作流无限自调用
        if (applicationId != null && applicationId.equals(parentState.getAppId())) {
            throw new ApiException("子应用不能引用当前应用");
        }
        // 取消发生在启动之前：不再启动子应用
        checkCancelled();

        // 父工作流位置指向本节点 → 子应用表单提交，需恢复续跑；子位置逐级下传，深层暂停点才得以保留
        ContentPosition position = positionParam();
        boolean isSubmit = position != null && id().equals(position.getId());
        // 上一轮落库的子记录 id 无条件读取：位置命中且 id 在，才认定为续跑
        String persistedSubChatRecordId = stringValue(scope().read(SUB_CHAT_RECORD_ID_KEY));
        boolean resuming = isSubmit && persistedSubChatRecordId != null;
        if (isSubmit && !resuming) {
            log.warn("应用节点[{}]缺少子应用对话记录 id，本次按全新运行处理", id());
        }
        ContentPosition subPosition = resuming ? position.getChildren() : null;

        String question = resolveQuestion(params);

        // 先定子记录 id 并落上下文，再启动子应用：子应用中途失败或被取消时，续跑仍能命中同一条记录
        String subChatRecordId = resuming ? persistedSubChatRecordId : IdWorker.get32UUID();
        scope().write(SUB_CHAT_RECORD_ID_KEY, subChatRecordId);

        ChatParams subParams = buildSubParams(params, parentParams, question, subChatRecordId, subPosition, resuming);
        ChatState subState = buildSubState(applicationId, parentState);

        // 续跑时接上暂停前已输出的内容，避免结果只剩表单之后的部分
        StringBuilder answer = new StringBuilder(resuming ? priorText(NodeField.RESULT) : "");
        StringBuilder reasoningContent = new StringBuilder(resuming ? priorText(NodeField.REASONING_CONTENT_SNAKE) : "");
        AtomicBoolean formPending = new AtomicBoolean(false);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        boolean forward = Boolean.TRUE.equals(params.getIsResult());

        ChatResponse response = chatService.chatMessage(subParams, subState, new ResultCallback<>() {
            @Override
            public void onEvent(ChatMessageVO message) {
                if (message == null || message.getContent() == null || isCancelled()) {
                    return;
                }
                for (MessageContent item : message.getContent()) {
                    if (item == null) {
                        continue;
                    }
                    accumulate(item, answer, reasoningContent);
                    // 子应用命中未提交的表单：以 FORM 信号向上传播，暂停父工作流等用户提交
                    if (TYPE_FORM.equals(item.getType()) && !Boolean.TRUE.equals(item.getIsSubmit())) {
                        formPending.set(true);
                    }
                    if (forward) {
                        forward(item);
                    }
                }
            }

            @Override
            public void onComplete() {
            }

            @Override
            public void onError(Throwable e) {
                // 子应用流错误不能被静默吞掉：记录后由节点以失败收口
                log.error("子应用对话流异常, applicationId={}", applicationId, e);
                failure.compareAndSet(null, e);
            }
        });

        // 子应用服务若改写了记录 id，以服务端的最终 id 为准重新落上下文
        String finalSubChatRecordId = subParams.getChatRecordId();
        if (finalSubChatRecordId != null && !finalSubChatRecordId.equals(subChatRecordId)) {
            scope().write(SUB_CHAT_RECORD_ID_KEY, finalSubChatRecordId);
        }

        writeOutcome(question, answer.toString(), reasoningContent.toString(), response);

        Throwable error = failure.get();
        if (error != null) {
            complete(NodeStatus.FAIL, null, error, null);
            return;
        }
        if (isCancelled()) {
            complete(NodeStatus.CANCELLED, null, null, null);
            return;
        }
        // 子应用命中表单：向上传播中断，暂停父工作流，等用户提交后按位置恢复
        complete(NodeStatus.SUCCESS, null, null, formPending.get() ? Signal.FORM : Signal.NONE);
    }

    // ==================== 入参组装 ====================

    private ChatParams buildSubParams(Params params, ChatParams parentParams, String question,
                                      String subChatRecordId, ContentPosition subPosition, boolean resuming) {
        return ChatParams.builder()
                .message(InputMessage.builder()
                        .type(MessageType.QUESTION)
                        .content(question)
                        .imageList(ossFiles(scope().resolve(params.getImageList()), "图片"))
                        .audioList(ossFiles(scope().resolve(params.getAudioList()), "音频"))
                        .documentList(ossFiles(scope().resolve(params.getDocumentList()), "文档"))
                        .otherList(ossFiles(scope().resolve(params.getOtherList()), "其他文件"))
                        .build())
                .chatId(subChatId(parentParams.getChatId(), params.getApplicationId()))
                .chatRecordId(subChatRecordId)
                // 续跑时带上位置与块 id：子应用据此从暂停点恢复，回显块才能更新原表单
                .position(subPosition)
                .chunkId(resuming ? parentParams.getChunkId() : null)
                .reChat(parentParams.getReChat())
                // 续跑时表单数据来自用户本次提交，不能用节点配置的引用重新解析
                .formData(resuming && parentParams.getFormData() != null
                        ? parentParams.getFormData()
                        : buildFormData(params))
                .stream(Boolean.TRUE)
                .build();
    }

    private ChatState buildSubState(String applicationId, ChatState parentState) {
        return ChatState.builder()
                .appId(applicationId)
                .chatUserId(parentState.getChatUserId())
                .chatUserType(parentState.getChatUserType())
                .chatUser(parentState.getChatUser())
                .chatUserGroup(parentState.getChatUserGroup())
                .source(parentState.getSource())
                .ipAddress(parentState.getIpAddress())
                // 调试态沿用父会话，子应用才取未发布的工作流版本
                .debug(Boolean.TRUE.equals(parentState.getDebug()))
                .build();
    }

    private String resolveQuestion(Params params) {
        Object value = scope().resolve(params.getQuestionReferenceAddress());
        return value == null ? "" : value.toString();
    }

    /**
     * 子应用会话 id：由父会话 id 与子应用 id 确定性派生，保证续跑时命中原会话。
     *
     * <p>派生规则与 Python 版 {@code uuid.uuid5(NAMESPACE_DNS, chat_id + application_id)} 对齐。
     * JDK 的 {@code UUID.nameUUIDFromBytes} 是 MD5 的版本 3，算法不同会算出另一个 id，
     * 因此这里自行实现版本 5。派生规则一旦变更，存量子会话会被算成新 id 而读不到历史。</p>
     */
    private static String subChatId(String parentChatId, String applicationId) {
        String seed = StringUtils.defaultString(parentChatId) + StringUtils.defaultString(applicationId);
        return uuid5(NAMESPACE_DNS, seed).toString();
    }

    /**
     * RFC 4122 版本 5 的 UUID：命名空间与名称拼接后取 SHA-1，再改写版本位与变体位。
     */
    private static UUID uuid5(UUID namespace, String name) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            digest.update(toBytes(namespace));
            digest.update(name.getBytes(StandardCharsets.UTF_8));
            byte[] hash = digest.digest();
            hash[6] &= 0x0f;
            hash[6] |= 0x50;
            hash[8] &= 0x3f;
            hash[8] |= (byte) 0x80;
            return fromBytes(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 不可用，无法派生子应用会话 id", e);
        }
    }

    private static byte[] toBytes(UUID uuid) {
        return ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
    }

    private static UUID fromBytes(byte[] bytes) {
        ByteBuffer buffer = ByteBuffer.wrap(bytes, 0, 16);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    private Map<String, Object> buildFormData(Params params) {
        Map<String, Object> formData = new LinkedHashMap<>();
        putFormData(formData, params.getUserInputFieldList());
        putFormData(formData, params.getApiInputFieldList());
        return formData;
    }

    private void putFormData(Map<String, Object> formData, List<InputField> fieldList) {
        if (fieldList == null) {
            return;
        }
        for (InputField field : fieldList) {
            Object value = scope().resolve(field.getValue());
            formData.put(field.getField(), value == null ? field.getDefault_value() : value);
        }
    }

    /**
     * 解析文件列表：缺 {@code fileId} 的文件无法被子应用消费，直接报错而不是静默丢弃。
     */
    private List<OssFile> ossFiles(Object resolved, String name) {
        if (!(resolved instanceof List<?> list)) {
            return List.of();
        }
        List<OssFile> files = new ArrayList<>(list.size());
        for (Object item : list) {
            OssFile file = toOssFile(item);
            if (file == null) {
                log.warn("应用节点[{}]忽略无法识别的{}: {}", id(), name, item);
                continue;
            }
            if (StringUtils.isBlank(file.getFileId())) {
                throw new ApiException("上传的" + name + "缺少 file_id，" + name + "上传失败");
            }
            files.add(file);
        }
        return files;
    }

    private static OssFile toOssFile(Object item) {
        if (item instanceof OssFile file) {
            return file;
        }
        if (item instanceof Map<?, ?>) {
            try {
                return JSON.parseObject(JSON.toJSONString(item), OssFile.class);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    // ==================== 输出转发 ====================

    /**
     * 把子应用产出的内容块转成引擎内容块并转发，位置包一层指向本节点。
     */
    private void forward(MessageContent item) {
        Content content = toContent(item);
        content.position(new ContentPosition(id(), null, content.position()));
        emit(content);
    }

    private Content toContent(MessageContent item) {
        NodeInfo info = nodeInfo(item);
        ContentPosition position = item.getPosition();
        String type = item.getType() == null ? TYPE_TEXT : item.getType();
        return switch (type) {
            case TYPE_REASONING -> new ReasoningContent(item.getId(), item.getContent(),
                    NodeStatus.RUNNING, info, position);
            case TYPE_TOOL -> new ToolContent(item.getId(), item.getName(), item.getArguments(),
                    item.getContent(), NodeStatus.RUNNING, info, position);
            case TYPE_FORM -> new FormContent(item.getId(), item.getFormFieldList(), item.getFormContentFormat(),
                    Boolean.TRUE.equals(item.getIsSubmit()), NodeStatus.RUNNING, info, position, item.getFormData());
            default -> new TextContent(item.getId(), item.getContent(), NodeStatus.RUNNING, info, position);
        };
    }

    /**
     * 累积子应用输出：文本进答案，推理进推理内容，其余类型只转发不累积。
     */
    private static void accumulate(MessageContent item, StringBuilder answer, StringBuilder reasoningContent) {
        String content = item.getContent();
        if (content == null || content.isEmpty()) {
            return;
        }
        if (TYPE_REASONING.equals(item.getType())) {
            reasoningContent.append(content);
        } else if (TYPE_TEXT.equals(item.getType()) || item.getType() == null) {
            answer.append(content);
        }
    }

    private NodeInfo nodeInfo(MessageContent item) {
        com.maxkb4j.common.domain.vo.NodeInfo source = item.getNodeInfo();
        return source == null
                ? nodeInfo()
                : new NodeInfo(source.getId(), source.getName(), toStatus(source.getStatus()));
    }

    private static NodeStatus toStatus(String status) {
        if (status == null) {
            return NodeStatus.RUNNING;
        }
        try {
            return NodeStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            return NodeStatus.RUNNING;
        }
    }

    /**
     * 结果写入节点上下文与详情：下游用 {@code [本节点id, result]} 引用。
     */
    private void writeOutcome(String question, String answer, String reasoningContent, ChatResponse response) {
        scope().write(NodeField.RESULT, answer);
        scope().write(NodeField.ANSWER, answer);
        scope().write(NodeField.REASONING_CONTENT_SNAKE, reasoningContent);

        int messageTokens = response == null ? 0 : intValue(response.getMessageTokens());
        int answerTokens = response == null ? 0 : intValue(response.getAnswerTokens());

        detail().put(NodeField.QUESTION, question);
        detail().put(NodeField.ANSWER, answer);
        detail().put(NodeField.REASONING_CONTENT, reasoningContent);
        detail().put(NodeField.MESSAGE_TOKENS, messageTokens);
        detail().put(NodeField.ANSWER_TOKENS, answerTokens);
        recordUsage(messageTokens, answerTokens);
    }

    // ==================== 参数读取 ====================

    private ChatParams chatParams() {
        Object value = scope().parameter(ParamField.CHAT_PARAMS);
        return value instanceof ChatParams params ? params : null;
    }

    private ChatState chatState() {
        Object value = scope().parameter(ParamField.CHAT_STATE);
        return value instanceof ChatState state ? state : null;
    }

    private ContentPosition positionParam() {
        Object value = scope().parameter(ParamField.POSITION);
        return value instanceof ContentPosition position ? position : null;
    }

    private String priorText(String key) {
        return StringUtils.defaultString(stringValue(scope().read(key)));
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static int intValue(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 应用节点参数。
     */
    @Data
    public static class Params {
        private String icon;
        private String name;
        private String applicationId;
        private List<String> questionReferenceAddress;
        private List<InputField> apiInputFieldList;
        private List<InputField> userInputFieldList;
        private List<String> imageList;
        private List<String> documentList;
        private List<String> audioList;
        private List<String> otherList;
        private Boolean isResult;
    }
}
