package com.maxkb4j.workflow.nodes;

import com.maxkb4j.application.service.IApplicationChatService;
import com.maxkb4j.common.cache.ChatInfoStore;
import com.maxkb4j.knowledge.service.IDocumentParseService;
import com.maxkb4j.knowledge.service.IDocumentService;
import com.maxkb4j.knowledge.service.IDocumentSplitService;
import com.maxkb4j.knowledge.service.IDocumentWebService;
import com.maxkb4j.knowledge.service.IRetrieveService;
import com.maxkb4j.model.service.IModelProviderService;
import com.maxkb4j.oss.service.IOssService;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.tool.service.IToolFormatterService;
import com.maxkb4j.tool.service.IToolProviderService;
import com.maxkb4j.workflow.enums.NodeType;
import com.maxkb4j.workflow.nodes.impl.AiChatNode;
import com.maxkb4j.workflow.nodes.impl.ApplicationNode;
import com.maxkb4j.workflow.nodes.impl.ConditionNode;
import com.maxkb4j.workflow.nodes.impl.DataSourceLocalNode;
import com.maxkb4j.workflow.nodes.impl.DataSourceWebNode;
import com.maxkb4j.workflow.nodes.impl.DirectReplyNode;
import com.maxkb4j.workflow.nodes.impl.DocumentExtractNode;
import com.maxkb4j.workflow.nodes.impl.DocumentSplitNode;
import com.maxkb4j.workflow.nodes.impl.FormNode;
import com.maxkb4j.workflow.nodes.impl.HttpNode;
import com.maxkb4j.workflow.nodes.impl.ImageGenerateNode;
import com.maxkb4j.workflow.nodes.impl.ImageUnderstandNode;
import com.maxkb4j.workflow.nodes.impl.IntentClassifyNode;
import com.maxkb4j.workflow.nodes.impl.KnowledgeWriteNode;
import com.maxkb4j.workflow.nodes.impl.LoopBreakNode;
import com.maxkb4j.workflow.nodes.impl.LoopContinueNode;
import com.maxkb4j.workflow.nodes.impl.LoopNode;
import com.maxkb4j.workflow.nodes.impl.LoopStartNode;
import com.maxkb4j.workflow.nodes.impl.McpNode;
import com.maxkb4j.workflow.nodes.impl.NL2SqlNode;
import com.maxkb4j.workflow.nodes.impl.ParameterExtractionNode;
import com.maxkb4j.workflow.nodes.impl.QuestionNode;
import com.maxkb4j.workflow.nodes.impl.RerankerNode;
import com.maxkb4j.workflow.nodes.impl.SearchKnowledgeNode;
import com.maxkb4j.workflow.nodes.impl.SpeechToTextNode;
import com.maxkb4j.workflow.nodes.impl.StartNode;
import com.maxkb4j.workflow.nodes.impl.TextToSpeechNode;
import com.maxkb4j.workflow.nodes.impl.ToolNode;
import com.maxkb4j.workflow.nodes.impl.UserSelectNode;
import com.maxkb4j.workflow.nodes.impl.VariableAggregationNode;
import com.maxkb4j.workflow.nodes.impl.VariableAssignNode;
import com.maxkb4j.workflow.nodes.impl.VariableSplittingNode;
import com.maxkb4j.workflow.registry.NodeFactory;
import com.maxkb4j.workflow.registry.NodeRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * 节点工厂注册。
 *
 * <p>节点实例每次派发都新建，节点类本身不是 Spring Bean；
 * 依赖由工厂持有，构造节点时通过构造器传入。</p>
 *
 * <p>所有服务依赖一律用 {@link ObjectProvider} 延迟解析：{@link NodeRegistry}
 * 构造时要收集全部工厂，而工厂的依赖（如应用对话服务）本身又依赖工作流引擎，
 * 直接注入会形成循环依赖。节点在执行期才创建，届时依赖早已就绪。</p>
 */
@Configuration
public class NodeFactoryConfig {

    // ==================== 无外部依赖 ====================

    @Bean
    public NodeFactory startNodeFactory() {
        return NodeFactory.of(NodeType.START, StartNode::new);
    }

    @Bean
    public NodeFactory conditionNodeFactory() {
        return NodeFactory.of(NodeType.CONDITION, ConditionNode::new);
    }

    @Bean
    public NodeFactory directReplyNodeFactory() {
        return NodeFactory.of(NodeType.REPLY, DirectReplyNode::new);
    }

    @Bean
    public NodeFactory variableAggregationNodeFactory() {
        return NodeFactory.of(NodeType.VARIABLE_AGGREGATE, VariableAggregationNode::new);
    }

    @Bean
    public NodeFactory variableSplittingNodeFactory() {
        return NodeFactory.of(NodeType.VARIABLE_SPLITTING, VariableSplittingNode::new);
    }

    @Bean
    public NodeFactory loopStartNodeFactory() {
        return NodeFactory.of(NodeType.LOOP_START, LoopStartNode::new);
    }

    @Bean
    public NodeFactory loopContinueNodeFactory() {
        return NodeFactory.of(NodeType.LOOP_CONTINUE, LoopContinueNode::new);
    }

    @Bean
    public NodeFactory loopBreakNodeFactory() {
        return NodeFactory.of(NodeType.LOOP_BREAK, LoopBreakNode::new);
    }

    @Bean
    public NodeFactory formNodeFactory() {
        return NodeFactory.of(NodeType.FORM, FormNode::new);
    }

    @Bean
    public NodeFactory userSelectNodeFactory() {
        return NodeFactory.of(NodeType.USER_SELECT, UserSelectNode::new);
    }

    @Bean
    public NodeFactory dataSourceLocalNodeFactory() {
        return NodeFactory.of(NodeType.DATA_SOURCE_LOCAL, DataSourceLocalNode::new);
    }

    // ==================== 依赖工作流引擎自身 ====================

    @Bean
    public NodeFactory loopNodeFactory(ObjectProvider<NodeRegistry> registry) {
        return NodeFactory.of(NodeType.LOOP, (definition, scope) ->
                new LoopNode(definition, scope, registry.getObject()));
    }

    // ==================== 依赖业务服务 ====================

    @Bean
    public NodeFactory variableAssignNodeFactory(ObjectProvider<ChatInfoStore> chatInfoStore) {
        return NodeFactory.of(NodeType.VARIABLE_ASSIGN, (definition, scope) ->
                new VariableAssignNode(definition, scope, chatInfoStore.getObject()));
    }

    @Bean
    public NodeFactory aiChatNodeFactory(ObjectProvider<IModelProviderService> modelFactory,
                                          ObjectProvider<IToolProviderService> toolProviderService,
                                          ObjectProvider<IToolFormatterService> toolFormatterService,
                                          ObjectProvider<IOssService> ossService) {
        return NodeFactory.of(NodeType.AI_CHAT, (definition, scope) -> new AiChatNode(
                definition, scope, modelFactory.getObject(), toolProviderService.getObject(),
                toolFormatterService.getObject(), ossService.getObject()));
    }

    @Bean
    public NodeFactory imageUnderstandNodeFactory(ObjectProvider<IModelProviderService> modelFactory,
                                                  ObjectProvider<IToolFormatterService> toolFormatterService,
                                                  ObjectProvider<IOssService> ossService) {
        return NodeFactory.of(NodeType.IMAGE_UNDERSTAND, (definition, scope) -> new ImageUnderstandNode(
                definition, scope, modelFactory.getObject(), toolFormatterService.getObject(),
                ossService.getObject()));
    }

    @Bean
    public NodeFactory questionNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.QUESTION, (definition, scope) ->
                new QuestionNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory intentClassifyNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.INTENT_CLASSIFY, (definition, scope) ->
                new IntentClassifyNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory parameterExtractionNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.PARAMETER_EXTRACTION, (definition, scope) ->
                new ParameterExtractionNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory rerankerNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.RERANKER, (definition, scope) ->
                new RerankerNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory nl2SqlNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.NL2SQL, (definition, scope) ->
                new NL2SqlNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory imageGenerateNodeFactory(ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.IMAGE_GENERATE, (definition, scope) ->
                new ImageGenerateNode(definition, scope, modelFactory.getObject()));
    }

    @Bean
    public NodeFactory textToSpeechNodeFactory(ObjectProvider<IOssService> ossService,
                                               ObjectProvider<IModelProviderService> modelFactory) {
        return NodeFactory.of(NodeType.TEXT_TO_SPEECH, (definition, scope) ->
                new TextToSpeechNode(definition, scope, ossService.getObject(), modelFactory.getObject()));
    }

    @Bean
    public NodeFactory speechToTextNodeFactory(ObjectProvider<IModelProviderService> modelFactory,
                                               ObjectProvider<IOssService> ossService) {
        return NodeFactory.of(NodeType.SPEECH_TO_TEXT, (definition, scope) ->
                new SpeechToTextNode(definition, scope, modelFactory.getObject(), ossService.getObject()));
    }

    @Bean
    public NodeFactory searchKnowledgeNodeFactory(ObjectProvider<IRetrieveService> retrieveService) {
        return NodeFactory.of(NodeType.SEARCH_KNOWLEDGE, (definition, scope) ->
                new SearchKnowledgeNode(definition, scope, retrieveService.getObject()));
    }

    @Bean
    public NodeFactory documentExtractNodeFactory(ObjectProvider<IDocumentParseService> documentParseService,
                                                  ObjectProvider<IOssService> ossService) {
        return NodeFactory.of(NodeType.DOCUMENT_EXTRACT, (definition, scope) ->
                new DocumentExtractNode(definition, scope,
                        documentParseService.getObject(), ossService.getObject()));
    }

    @Bean
    public NodeFactory documentSplitNodeFactory(ObjectProvider<IDocumentSplitService> documentSplitService) {
        return NodeFactory.of(NodeType.DOCUMENT_SPLIT, (definition, scope) ->
                new DocumentSplitNode(definition, scope, documentSplitService.getObject()));
    }

    @Bean
    public NodeFactory knowledgeWriteNodeFactory(ObjectProvider<IDocumentService> documentService) {
        return NodeFactory.of(NodeType.KNOWLEDGE_WRITE, (definition, scope) ->
                new KnowledgeWriteNode(definition, scope, documentService.getObject()));
    }

    @Bean
    public NodeFactory dataSourceWebNodeFactory(ObjectProvider<IDocumentWebService> documentWebService) {
        return NodeFactory.of(NodeType.DATA_SOURCE_WEB, (definition, scope) ->
                new DataSourceWebNode(definition, scope, documentWebService.getObject()));
    }

    @Bean
    public NodeFactory toolNodeFactory(ObjectProvider<IToolExecuteService> toolExecuteService) {
        return NodeFactory.of(Set.of(NodeType.TOOL, NodeType.TOOL_LIB), (definition, scope) ->
                new ToolNode(definition, scope, toolExecuteService.getObject()));
    }

    @Bean
    public NodeFactory mcpNodeFactory(ObjectProvider<IToolExecuteService> toolExecuteService) {
        return NodeFactory.of(NodeType.MCP, (definition, scope) ->
                new McpNode(definition, scope, toolExecuteService.getObject()));
    }

    @Bean
    public NodeFactory httpNodeFactory(ObjectProvider<IToolExecuteService> toolExecuteService) {
        return NodeFactory.of(NodeType.HTTP_CLIENT, (definition, scope) ->
                new HttpNode(definition, scope, toolExecuteService.getObject()));
    }

    @Bean
    public NodeFactory applicationNodeFactory(ObjectProvider<IApplicationChatService> chatService) {
        return NodeFactory.of(NodeType.APPLICATION, (definition, scope) ->
                new ApplicationNode(definition, scope, chatService.getObject()));
    }
}
