package com.maxkb4j.start;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.application.dto.ChatResponse;
import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 工作流引擎端到端验证：用真实数据库里已发布的应用跑通一次完整对话。
 *
 * <p>覆盖 Spring 装配、真实图解析、节点派发、流式内容块转发、答案与运行时详情汇总。
 * 需要开发库可连、模型可调，因此不纳入常规单测，由 {@code -Dtest=WorkflowEngineEndToEndTest} 显式触发。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
class WorkflowEngineEndToEndTest {

    /** 数据库中已发布的「ai对话节点」应用。 */
    private static final String APP_ID = "8ffd3611a605bdb61504844e00865588";

    @Autowired
    private IApplicationChatService chatService;

    @Test
    void 已发布应用经新引擎完成一次对话() {
        ChatParams params = ChatParams.builder()
                .message(InputMessage.builder().type("QUESTION").content("hello, who are you?").build())
                .chatId(IdWorker.get32UUID())
                .chatRecordId(IdWorker.get32UUID())
                .stream(false)
                .build();
        ChatState state = ChatState.builder()
                .appId(APP_ID)
                .chatUserId(IdWorker.get32UUID())
                .chatUserType(ChatUserType.ANONYMOUS_USER)
                .chatUser(new JSONObject())
                .chatUserGroup(new JSONObject())
                .source(ChatSource.ONLINE)
                .ipAddress("127.0.0.1")
                .build();

        List<ChatMessageVO> events = new CopyOnWriteArrayList<>();
        ChatResponse response = chatService.chatMessage(params, state, new ResultCallback<>() {
            @Override
            public void onEvent(ChatMessageVO message) {
                events.add(message);
            }

            @Override
            public void onComplete() {
            }

            @Override
            public void onError(Throwable e) {
            }
        });

        System.out.println("=== 回答数 === " + response.getAnswers().size());
        System.out.println("=== 回答 ===");
        System.out.println(response.getAnswer());
        System.out.println("=== 详情节点 ===");
        response.getRunDetails().forEach((nodeId, detail) ->
                System.out.println(nodeId + " -> " + detail));
        System.out.println("=== 内容块数 === " + events.size());
        events.forEach(event -> System.out.println("  块: " + event));

        assertThat(response.getAnswers())
                .as("应产出至少一条回答")
                .isNotEmpty();
        assertThat(response.getAnswer())
                .as("回答内容不应为空")
                .isNotBlank();
        assertThat(response.getRunDetails())
                .as("应产出节点运行时详情")
                .isNotEmpty();
        assertThat(events)
                .as("流式内容块应转发到回调")
                .isNotEmpty();
    }
}
