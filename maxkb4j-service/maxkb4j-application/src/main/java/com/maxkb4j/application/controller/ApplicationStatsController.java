package com.maxkb4j.application.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.ChatQueryDTO;
import com.maxkb4j.application.service.ApplicationStatsService;
import com.maxkb4j.application.vo.ApplicationStatisticsVO;
import com.maxkb4j.application.vo.TokenAndChatRecordCountVO;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.tool.service.IToolApi;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@Tag(name = "APP应用管理", description = "APP应用管理")
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class ApplicationStatsController {

    private final ApplicationStatsService applicationStatsService;


    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/application_stats")
    public R<List<ApplicationStatisticsVO>> applicationStats(@PathVariable("id") String id, ChatQueryDTO query) {
        return R.data(applicationStatsService.applicationStats(id, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/application_token_usage/{current}/{size}")
    public R<IPage<TokenAndChatRecordCountVO>> getTokenUsage(@PathVariable("id") String id,
                                                             @PathVariable("current") int current,
                                                             @PathVariable("size") int size,
                                                             ChatQueryDTO query) {
        return R.data(applicationStatsService.getTokenUsage(id, current, size, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/application_token_usage/export")
    public void applicationTokenUsageExport(@PathVariable("id") String id,
                                            ChatQueryDTO query,
                                            @RequestParam(value = "startTime", required = false) String startTime,
                                            @RequestParam(value = "endTime", required = false) String endTime,
                                            HttpServletResponse response) throws IOException {
        if (startTime != null && !startTime.isEmpty()) {
            query.setStartTime(startTime);
        }
        if (endTime != null && !endTime.isEmpty()) {
            query.setEndTime(endTime);
        }
        applicationStatsService.exportTokenUsage(id, query, response);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/top_questions/{current}/{size}")
    public R<IPage<TokenAndChatRecordCountVO>> topQuestions(@PathVariable("id") String id,
                                                          @PathVariable("current") int current,
                                                          @PathVariable("size") int size,
                                                          ChatQueryDTO query) {
        return R.data(applicationStatsService.topQuestions(id, current, size, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/top_questions/export")
    public void topQuestionsExport(@PathVariable("id") String id,
                                   ChatQueryDTO query,
                                   @RequestParam(value = "startTime", required = false) String startTime,
                                   @RequestParam(value = "endTime", required = false) String endTime,
                                   HttpServletResponse response) throws IOException {
        if (startTime != null && !startTime.isEmpty()) {
            query.setStartTime(startTime);
        }
        if (endTime != null && !endTime.isEmpty()) {
            query.setEndTime(endTime);
        }
        applicationStatsService.exportTopQuestions(id, query, response);
    }

    @SaCheckLogin(type = LoginType.ADMIN)
    @GetMapping("/application/{id}/chat_record/aggregation")
    public R<Integer> chatRecordAggregation(@PathVariable("id") String id,ChatQueryDTO query) {
        return R.data(applicationStatsService.chatRecordCount(id,query));
    }

    @SaCheckLogin(type = LoginType.ADMIN)
    @GetMapping("/application/{id}/tokens/aggregation")
    public R<Integer> tokensAggregation(@PathVariable("id") String id,ChatQueryDTO query) {
        return R.data(applicationStatsService.tokensCount(id,query));
    }


}
