package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.application.dto.ChatQueryDTO;
import com.maxkb4j.application.dto.HistoricalConversation;
import com.maxkb4j.application.entity.ApplicationChatEntity;
import com.maxkb4j.common.domain.dto.ChatState;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 应用对话服务「对内」接口。
 */
public interface IApplicationChatService extends IApplicationChatApi, IService<ApplicationChatEntity> {

    IPage<ApplicationChatEntity> chatLogs(String appId, int page, int size, ChatQueryDTO query);

    /**
     * 分页查询指定用户在某应用下的历史会话（按创建时间倒序）。
     */
    IPage<HistoricalConversation> historicalConversation(String appId, String userId, int current, int size);

    boolean updateByApplicationId(String appId, String chatId, ApplicationChatEntity chatEntity);

    boolean deleteByApplicationId(String appId, String chatId);

    /**
     * 按 chatId 批量级联删除会话及其聊天记录（事务保证）。
     */
    void deleteByChatIds(List<String> chatIds);

    void chatExport(String appId, List<String> ids, HttpServletResponse response) throws IOException;


}