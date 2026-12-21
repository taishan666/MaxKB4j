package com.maxkb4j.application.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.application.dto.AddChatImproveDTO;
import com.maxkb4j.application.dto.ChatImproveDTO;
import com.maxkb4j.application.entity.ApplicationChatRecordEntity;
import com.maxkb4j.application.vo.ChatRecordVO;
import com.maxkb4j.knowledge.dto.ParagraphDTO;

import java.util.List;

/**
 * 应用对话记录服务「对内」接口。
 */
public interface IApplicationChatRecordService extends IApplicationChatRecordApi, IService<ApplicationChatRecordEntity> {

    /**
     * 读取上一轮持久化的工作流上下文快照，用于断点续跑；记录不存在或未持久化时返回 null。
     *
     * <p>只按记录 id 定位，与 Python 版按 id 直接加载一致：记录 id 是主键，HTTP 入口
     * 已由 {@code checkChatAccess} 校验记录归属，内部嵌套调用（子应用 / 触发器 / MCP）
     * 的 id 由调用方自行派生，再叠加会话 id 约束只会让续跑在派生规则变化时失效。</p>
     */
    JSONObject getWorkflowContext(String chatRecordId);

    /**
     * 读取上一轮持久化的节点运行时详情，用于断点续跑时保留已执行节点的详情；不存在时返回 null。
     */
    JSONArray getRunDetails(String chatRecordId);

    /**
     * 读取上一轮持久化的消息块，用于断点续跑时按 id 合并；记录不存在或未持久化时返回 null。
     */
    JSONArray getMessages(String chatRecordId);


    IPage<ChatRecordVO> chatRecordPage(String appId, String chatId, int current, int size);

    boolean addChatLogs(String appId, AddChatImproveDTO dto);

    ApplicationChatRecordEntity improveChatLog(String appId, String chatId, String chatRecordId, String knowledgeId, String docId, ChatImproveDTO dto);

    boolean removeImproveChatLog(String appId, String chatId, String chatRecordId, String knowledgeId, String docId, String paragraphId);

    List<ParagraphDTO> improveChatLog(String appId, String chatId, String chatRecordId);

    List<ApplicationChatRecordEntity> listByAppIdAndChatUserId(String applicationId, String chatUserId, int pageSize, int offset);

    long countByAppIdAndChatUserId(String applicationId, String chatUserId);

    List<ChatRecordVO> listVOByIds(String chatId, List<String> ids);
}