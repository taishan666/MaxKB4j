package com.maxkb4j.workflow.nodes.impl;
import com.maxkb4j.workflow.consts.WorkflowConstants.NodeField;
import com.maxkb4j.workflow.consts.WorkflowConstants.ChatField;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.core.assistant.NL2SqlAssistant;
import com.maxkb4j.core.langchain4j.AiChatMemory;
import com.maxkb4j.core.langchain4j.AiServiceFactory;
import com.maxkb4j.core.util.DatabaseUtil;
import com.maxkb4j.model.service.IModelProviderApi;
import com.maxkb4j.workflow.context.HistoryResolver;
import com.maxkb4j.workflow.context.NodeScope;
import com.maxkb4j.workflow.context.WorkflowContext;
import com.maxkb4j.workflow.logic.LfNode;
import com.maxkb4j.workflow.model.ModelAwareParams;
import com.maxkb4j.workflow.model.ModelConfig;
import com.maxkb4j.workflow.nodes.ModelConfigResolver;
import com.maxkb4j.workflow.nodes.WorkflowNode;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.Result;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.util.List;

/**
 * 自然语言转 SQL 节点：让模型按库表结构生成 SQL 并执行。
 */
@Slf4j
public class NL2SqlNode extends WorkflowNode {

    /** 全局作用域中会话 id 的键。 */
    private static final String CHAT_ID = ChatField.CHAT_ID;

    private final IModelProviderApi modelProviderApi;

    public NL2SqlNode(LfNode definition, NodeScope scope, IModelProviderApi modelProviderApi) {
        super(definition, scope);
        this.modelProviderApi = modelProviderApi;
    }

    @Override
    protected void execute() {
        Params params = scope().params(Params.class);
        DatabaseSetting setting = params.getDatabaseSetting();
        Object rawQuestion = scope().resolve(params.getQuestionReferenceAddress());
        String question = rawQuestion == null ? null : rawQuestion.toString();

        ModelConfig modelConfig = ModelConfigResolver.resolve(scope(), params);
        ChatModel chatModel = modelProviderApi.buildChatModel(
                modelConfig.getModelId(), modelConfig.getModelParamsSetting());

        DataSource dataSource = DatabaseUtil.getDataSource(
                setting.getType(), setting.getHost(), setting.getPort(),
                setting.getUsername(), setting.getPassword(), setting.getDatabase());
        try {
            String sqlDialect = DatabaseUtil.getSqlDialect(dataSource);
            String databaseStructure = DatabaseUtil.generateDDL(dataSource);
            List<ChatMessage> historyMessages = HistoryResolver.resolve(
                    scope(), params.getDialogueNumber(), params.getDialogueType(), id());

            Object chatId = scope().readFrom(WorkflowContext.GLOBAL, CHAT_ID);
            NL2SqlAssistant assistant = AiServiceFactory.builder(NL2SqlAssistant.class)
                    .chatModel(chatModel)
                    .chatMemory(AiChatMemory.withMessages(
                            chatId == null ? null : chatId.toString(), historyMessages))
                    .build();

            Result<String> result = assistant.generateSqlQuery(sqlDialect, databaseStructure, question);
            // 执行清洗后的 SQL（去除 markdown 代码块围栏），而非模型原始输出
            String sql = DatabaseUtil.cleanSql(result.content());
            String sqlResult = DatabaseUtil.executeSqlQuery(sql, dataSource);

            detail().put(NodeField.QUESTION, question);
            writeUsage(result.tokenUsage());
            scope().write(NodeField.SQL, sql);
            scope().write(NodeField.RESULT, sqlResult);
        } finally {
            // 每次调用都会新建带连接池与后台线程的数据源，必须关闭，否则持续泄漏
            if (dataSource instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                } catch (Exception e) {
                    log.warn("关闭 NL2SQL 数据源失败", e);
                }
            }
        }
    }

    private void writeUsage(TokenUsage tokenUsage) {
        if (tokenUsage == null) {
            return;
        }
        recordUsage(tokenUsage.inputTokenCount(), tokenUsage.outputTokenCount());
        detail().put(NodeField.MESSAGE_TOKENS, tokenUsage.inputTokenCount());
        detail().put(NodeField.ANSWER_TOKENS, tokenUsage.outputTokenCount());
    }

    /**
     * 自然语言转 SQL 节点参数。
     */
    @Data
    public static class Params implements ModelAwareParams {
        private String modelId;
        private String modelIdType;
        private List<String> modelIdReference;
        private JSONObject modelParamsSetting;
        private String dialogueType;
        private int dialogueNumber;
        private DatabaseSetting databaseSetting;
        private List<String> questionReferenceAddress;
    }

    /**
     * 目标数据库连接配置。
     */
    @Data
    public static class DatabaseSetting {
        private String type;
        private String host;
        private Integer port;
        private String username;
        private String password;
        private String database;
        private String query;
    }
}
