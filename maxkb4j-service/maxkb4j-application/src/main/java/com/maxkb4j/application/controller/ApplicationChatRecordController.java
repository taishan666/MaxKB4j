package com.maxkb4j.application.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.AddChatImproveDTO;
import com.maxkb4j.application.dto.ChatImproveDTO;
import com.maxkb4j.application.entity.ApplicationChatRecordEntity;
import com.maxkb4j.application.service.IApplicationChatRecordInternalService;
import com.maxkb4j.application.vo.ApplicationChatRecordVO;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.knowledge.dto.ParagraphDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class ApplicationChatRecordController {

    private final IApplicationChatRecordInternalService chatRecordService;

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @GetMapping("/application/{id}/chat/{chatId}/chat_record/{chatRecordId}")
    public R<ApplicationChatRecordVO> chatRecord(@PathVariable String id, @PathVariable String chatId, @PathVariable String chatRecordId) {
        return R.data(chatRecordService.getChatRecordInfo(id,chatId, chatRecordId));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_READ)
    @GetMapping("/application/{id}/chat/{chatId}/chat_record/{current}/{size}")
    public R<IPage<ApplicationChatRecordVO>> chatRecordPage(@PathVariable String id, @PathVariable String chatId, @PathVariable int current, @PathVariable int size) {
        return R.data(chatRecordService.chatRecordPage(id, chatId, current, size));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_ADD_KNOWLEDGE)
    @PostMapping("/application/{id}/add_knowledge")
    public R<Boolean> addKnowledge(@PathVariable("id") String id, @Valid @RequestBody AddChatImproveDTO dto) {
        return R.status(chatRecordService.addChatLogs(id, dto));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_ANNOTATION)
    @PutMapping("/application/{id}/chat/{chatId}/chat_record/{chatRecordId}/knowledge/{knowledgeId}/document/{docId}/improve")
    public R<ApplicationChatRecordVO> improveChatLog(@PathVariable("id") String id, @PathVariable("chatId") String chatId, @PathVariable("chatRecordId") String chatRecordId, @PathVariable("knowledgeId") String knowledgeId, @PathVariable("docId") String docId, @Valid @RequestBody ChatImproveDTO dto) {
        ApplicationChatRecordEntity e = chatRecordService.improveChatLog(id, chatId, chatRecordId, knowledgeId, docId, dto);
        return R.data(e == null ? null : BeanUtil.copy(e, ApplicationChatRecordVO.class));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_ANNOTATION)
    @DeleteMapping("/application/{id}/chat/{chatId}/chat_record/{chatRecordId}/knowledge/{knowledgeId}/document/{docId}/paragraph/{paragraphId}/improve")
    public R<Boolean> improveChatLog(@PathVariable("id") String id, @PathVariable("chatId") String chatId, @PathVariable("chatRecordId") String chatRecordId, @PathVariable("knowledgeId") String knowledgeId, @PathVariable("docId") String docId, @PathVariable("paragraphId") String paragraphId) {
        return R.status(chatRecordService.removeImproveChatLog(id, chatId, chatRecordId, knowledgeId, docId, paragraphId));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_CHAT_LOG_ANNOTATION)
    @GetMapping("/application/{id}/chat/{chatId}/chat_record/{chatRecordId}/improve")
    public R<List<ParagraphDTO>> improveChatLog(@PathVariable("id") String id, @PathVariable("chatId") String chatId, @PathVariable("chatRecordId") String chatRecordId) {
        return R.data(chatRecordService.improveChatLog(id, chatId, chatRecordId));
    }


}
