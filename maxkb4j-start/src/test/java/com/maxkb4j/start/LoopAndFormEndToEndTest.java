package com.maxkb4j.start;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.maxkb4j.common.domain.dto.ChatParams;
import com.maxkb4j.common.domain.dto.ChatState;
import com.maxkb4j.common.domain.dto.InputMessage;
import com.maxkb4j.common.domain.vo.ChatMessageVO;
import com.maxkb4j.common.domain.vo.ResultCallback;
import com.maxkb4j.common.enums.ChatSource;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.workflow.logic.LogicFlow;
import com.maxkb4j.workflow.model.IWorkflow;
import com.maxkb4j.workflow.model.WorkflowSpec;
import com.maxkb4j.workflow.service.IWorkFlowActuator;
import com.maxkb4j.workflow.service.WorkflowFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 循环与表单暂停的端到端验证：走应用入口、真实注册表与 Spring 装配。
 *
 * <p>循环节点的工厂依赖 {@code ObjectProvider<NodeRegistry>} 延迟解析，
 * 只有真正建节点时才会取注册表——这里验证该延迟解析在运行期确实可用。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("dev")
class LoopAndFormEndToEndTest {

    @Autowired
    private WorkflowFactory workflowFactory;

    @Autowired
    private IWorkFlowActuator workFlowActuator;

    @Test
    void 循环节点按次数迭代且循环后节点继续执行() {
        JSONObject loopBody = new JSONObject();
        loopBody.put("nodes", new JSONArray(List.of(
                node("loop-start-node", "loop-start-node", "循环开始"),
                node("body", "variable-assign-node", "循环体"))));
        loopBody.put("edges", new JSONArray(List.of(
                edge("loop-start-node", "body", "loop-start-node_right"))));

        JSONObject loopData = new JSONObject();
        loopData.put("loopType", "NUMBER");
        loopData.put("number", 3);
        loopData.put("loopBody", loopBody);

        JSONObject flow = new JSONObject();
        flow.put("nodes", new JSONArray(List.of(
                node("start-node", "start-node", "开始"),
                nodeWithData("loop", "loop-node", "循环", loopData),
                node("after", "reply-node", "循环后"))));
        flow.put("edges", new JSONArray(List.of(
                edge("start-node", "loop", "start-node_right"),
                edge("loop", "after", "loop_right"))));

        IWorkflow workflow = execute(flow);

        JSONObject details = workflow.output().runtimeDetails();
        assertThat(details.keySet()).contains("start-node", "loop", "after");
        assertThat(details.getJSONObject("loop").getJSONArray("children"))
                .as("应记录三轮迭代详情")
                .hasSize(3);
        assertThat(details.getJSONObject("loop").getInteger("current_index")).isEqualTo(2);
    }

    @Test
    void 表单未提交时挂起且不派发后继() {
        JSONObject formData = new JSONObject();
        formData.put("formFieldList", new JSONArray());
        formData.put("formContentFormat", "请填写：{{form}}");

        JSONObject flow = new JSONObject();
        flow.put("nodes", new JSONArray(List.of(
                node("start-node", "start-node", "开始"),
                nodeWithData("form", "form-node", "表单", formData),
                node("after", "reply-node", "提交后"))));
        flow.put("edges", new JSONArray(List.of(
                edge("start-node", "form", "start-node_right"),
                edge("form", "after", "form_right"))));

        IWorkflow workflow = execute(flow);

        JSONObject details = workflow.output().runtimeDetails();
        assertThat(details.keySet()).contains("start-node", "form");
        assertThat(details.keySet())
                .as("挂起后不应执行后继节点")
                .doesNotContain("after");
        assertThat(details.getJSONObject("form").getBoolean("is_submit")).isFalse();
    }

    private IWorkflow execute(JSONObject flow) {
        ChatParams chatParams = ChatParams.builder()
                .message(InputMessage.builder().type("QUESTION").content("e2e").build())
                .chatId(IdWorker.get32UUID())
                .chatRecordId(IdWorker.get32UUID())
                .stream(false)
                .build();
        ChatState chatState = ChatState.builder()
                .appId("e2e-app")
                .chatUserId(IdWorker.get32UUID())
                .chatUserType(ChatUserType.ANONYMOUS_USER)
                .chatUser(new JSONObject())
                .chatUserGroup(new JSONObject())
                .source(ChatSource.ONLINE)
                .ipAddress("127.0.0.1")
                .build();

        List<ChatMessageVO> events = new CopyOnWriteArrayList<>();
        IWorkflow workflow = workflowFactory.create(WorkflowSpec.application(LogicFlow.newInstance(flow))
                .chatParams(chatParams)
                .chatState(chatState)
                .callback(new ResultCallback<>() {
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
                })
                .build());

        workFlowActuator.execute(workflow);
        return workflow;
    }

    private JSONObject node(String id, String type, String name) {
        return nodeWithData(id, type, name, new JSONObject());
    }

    private JSONObject nodeWithData(String id, String type, String name, JSONObject nodeData) {
        JSONObject properties = new JSONObject();
        properties.put("nodeName", name);
        properties.put("nodeData", nodeData);
        JSONObject node = new JSONObject();
        node.put("id", id);
        node.put("type", type);
        node.put("properties", properties);
        return node;
    }

    private JSONObject edge(String source, String target, String anchor) {
        JSONObject edge = new JSONObject();
        edge.put("id", source + "->" + target);
        edge.put("sourceNodeId", source);
        edge.put("targetNodeId", target);
        edge.put("sourceAnchorId", anchor);
        return edge;
    }
}
