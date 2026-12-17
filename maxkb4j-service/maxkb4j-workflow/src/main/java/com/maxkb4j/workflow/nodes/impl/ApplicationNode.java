package com.maxkb4j.workflow.nodes.impl;

import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.MessageContent;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.enums.NodeStatus;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.message.Content;
import com.maxkb4j.workflow.message.NodeInfo;
import com.maxkb4j.workflow.message.Position;
import com.maxkb4j.workflow.message.ReasoningContent;
import com.maxkb4j.workflow.message.TextContent;
import com.maxkb4j.workflow.message.ToolContent;
import com.maxkb4j.workflow.model.InputField;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import com.maxkb4j.workflow.signal.Signal;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 应用节点：把问题交给另一个应用处理，并转发其输出。
 *
 * <p>子应用通过应用服务调用，自带会话记录与持久化，本节点只负责组装入参、
 * 转发输出与把子应用的表单暂停向上传播。</p>
 */
@Slf4j
public class ApplicationNode extends WorkflowNode {

    /** 执行参数中父会话参数的键。 */
    private static final String CHAT_PARAMS_PARAM = "chat_params";
    /** 执行参数中父会话状态的键。 */
    private static final String CHAT_STATE_PARAM = "chat_state";
    /** 表单渲染标签，出现在子应用消息里即代表等待用户提交。 */
    private static final String FORM_RENDER_TAG = "<form_render>";
    /** 卡片选择渲染标签。 */
    private static final String CARD_SELECTION_RENDER_TAG = "<card_selection_render>";

    private final IApplicationChatService chatService;

    public ApplicationNode(LfNode definition, NodeScope scope, IApplicationChatService chatService) {
        super(definition, scope);
        this.chatService = chatService;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        ChatParams parentParams = chatParams();
        ChatState parentState = chatState();
        if (parentParams == null || parentState == null) {
            scope().write("result", "");
            return;
        }

        Object rawQuestion = scope().resolve(params.getQuestionReferenceAddress());
        String question = rawQuestion == null ? "" : rawQuestion.toString();

        Map<String, Object> formData = new LinkedHashMap<>();
        formData.putAll(buildFormData(params.getUserInputFieldList()));
        formData.putAll(buildFormData(params.getApiInputFieldList()));

        ChatParams subParams = ChatParams.builder()
                .message(InputMessage.builder().type("QUESTION").content(question).build())
                .chatId(parentParams.getChatId() + "_" + params.getApplicationId())
                .chatRecordId(childChatRecordId(parentParams))
                .runtimeNodeId(childRuntimeNodeId(parentParams))
                .reChat(parentParams.getReChat())
                .imageList(ossFiles(scope().resolve(params.getImageList())))
                .audioList(ossFiles(scope().resolve(params.getAudioList())))
                .documentList(ossFiles(scope().resolve(params.getDocumentList())))
                .otherList(ossFiles(scope().resolve(params.getOtherList())))
                .formData(formData)
                .nodeData(parentParams.getNodeData())
                .build();
        ChatState subState = ChatState.builder()
                .appId(params.getApplicationId())
                .chatUserId(parentState.getChatUserId())
                .chatUserType(parentState.getChatUserType())
                .build();

        boolean isResult = Boolean.TRUE.equals(params.getIsResult());
        AtomicBoolean formPending = new AtomicBoolean(false);
        ChatResponse response = chatService.chatMessage(subParams, subState,
                new ResultCallback<>() {
                    @Override
                    public void onEvent(ChatMessageVO message) {
                        if (isFormPending(message)) {
                            formPending.set(true);
                        }
                        if (isResult) {
                            forward(message);
                        }
                    }

                    @Override
                    public void onComplete() {
                    }

                    @Override
                    public void onError(Throwable e) {
                        // 记录子应用流错误，防止失败被静默吞掉
                        log.error("子应用对话流异常", e);
                    }
                });

        detail().put("question", question);
        detail().put("answer", response.getAnswer());
        detail().put("messageTokens", response.getMessageTokens());
        detail().put("answerTokens", response.getAnswerTokens());
        recordUsage(response.getMessageTokens(), response.getAnswerTokens());

        scope().write("result", response.getAnswer());
        scope().write("answer", response.getAnswer());

        complete(NodeStatus.SUCCESS, null, null, formPending.get() ? Signal.FORM : Signal.NONE);
    }

    /**
     * 把子应用产出的消息转成内容块转发，位置包一层指向本节点。
     */
    private void forward(ChatMessageVO message) {
        if (message == null || message.getContent() == null || message.getContent().isEmpty()) {
            return;
        }
        for (MessageContent item : message.getContent()) {
            Content content = toContent(item);
            if (content == null) {
                continue;
            }
            content.position(new Position(id(), null, content.position()));
            emit(content);
        }
    }

    private Content toContent(MessageContent item) {
        NodeInfo info = item.getNodeInfo() == null
                ? nodeInfo()
                : new NodeInfo(item.getNodeInfo().getId(), item.getNodeInfo().getName(), NodeStatus.STARTED);
        Position position = Position.of(info.id());
        String type = item.getType() == null ? "TEXT" : item.getType();
        return switch (type) {
            case "REASONING" -> new ReasoningContent(item.getId(), item.getContent(),
                    NodeStatus.STARTED, info, position);
            case "TOOL" -> new ToolContent(item.getId(), item.getName(), item.getArguments(),
                    item.getContent(), NodeStatus.STARTED, info, position);
            default -> new TextContent(item.getId(), item.getContent(), NodeStatus.STARTED, info, position);
        };
    }

    /**
     * 子应用消息里带表单或卡片渲染标签，说明它在等用户提交。
     */
    private boolean isFormPending(ChatMessageVO message) {
        if (message == null || message.getContent() == null || message.getContent().isEmpty()) {
            return false;
        }
        String content = message.getContent().getFirst().getContent();
        return content != null
                && (content.contains(FORM_RENDER_TAG) || content.contains(CARD_SELECTION_RENDER_TAG));
    }

    private Map<String, Object> buildFormData(List<InputField> fieldList) {
        Map<String, Object> formData = new LinkedHashMap<>();
        if (fieldList == null) {
            return formData;
        }
        for (InputField field : fieldList) {
            Object value = scope().resolve(field.getValue());
            formData.put(field.getField(), value == null ? field.getDefault_value() : value);
        }
        return formData;
    }

    private List<OssFile> ossFiles(Object resolved) {
        if (!(resolved instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().filter(OssFile.class::isInstance).map(OssFile.class::cast).toList();
    }

    private ChatParams chatParams() {
        Object value = scope().parameter(CHAT_PARAMS_PARAM);
        return value instanceof ChatParams params ? params : null;
    }

    private ChatState chatState() {
        Object value = scope().parameter(CHAT_STATE_PARAM);
        return value instanceof ChatState state ? state : null;
    }

    private String childChatRecordId(ChatParams parentParams) {
        return parentParams.getChildNode() == null ? null : parentParams.getChildNode().getChatRecordId();
    }

    private String childRuntimeNodeId(ChatParams parentParams) {
        return parentParams.getChildNode() == null ? null : parentParams.getChildNode().getRuntimeNodeId();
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
