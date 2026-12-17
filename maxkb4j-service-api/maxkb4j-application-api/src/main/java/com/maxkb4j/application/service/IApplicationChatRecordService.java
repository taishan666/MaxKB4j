package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ApplicationChatRecordDTO;
import com.maxkb4j.application.vo.ChatRecordVO;

import java.util.List;

public interface IApplicationChatRecordService {

    ChatRecordVO getChatRecordInfo(String appId, String chatId, String chatRecordId);

    IPage<ChatRecordVO> chatRecordPage(String chatId, int current, int size);

    void updateDtoById(ApplicationChatRecordDTO applicationChatDTO);

    List<ApplicationChatRecordDTO> listVoteStatusByChatId(String chatIds);
}
