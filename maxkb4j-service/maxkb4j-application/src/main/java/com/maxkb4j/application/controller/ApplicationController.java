package com.maxkb4j.application.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.service.*;
import com.maxkb4j.application.vo.ApplicationListVO;
import com.maxkb4j.application.vo.ApplicationStatisticsVO;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.common.annotation.RateLimit;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.domain.dto.MessageDTO;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.enums.RateLimitKeyType;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.tool.service.IToolApi;
import com.maxkb4j.tool.vo.McpToolVO;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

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
public class ApplicationController {

    private final IToolApi toolApi;
    private final IApplicationService applicationService;
    private final ApplicationExportService exportService;
    private final ApplicationStatsService applicationStatsService;
    private final IApplicationSpeechApi applicationSpeechApi;
    private final ApplicationPromptService applicationPromptService;

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/application")
    public R<List<ApplicationListVO>> listApps(String folderId) {
        return R.data(applicationService.listApps(folderId));
    }

    @RateLimit(limit = 5, window = 10, keyType = RateLimitKeyType.USER)
    @SaCheckPerm(PermissionEnum.APPLICATION_CREATE)
    @PostMapping("/application")
    public R<ApplicationVO> createApp(@Valid @RequestBody ApplicationDTO application) {
        return R.data(applicationService.createApp(application));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_IMPORT)
    @PostMapping("/application/folder/{folderId}/import")
    public R<Boolean> appImport(@PathVariable String folderId, MultipartFile file) {
        return R.status(exportService.appImport(folderId, file));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EDIT)
    @PutMapping("/application/{id}/publish")
    public R<ApplicationVO> publish(@PathVariable("id") String id, @RequestBody JSONObject params) {
        ApplicationEntity e = applicationService.publish(id, params);
        return R.data(e == null ? null : BeanUtil.copy(e, ApplicationVO.class));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EXPORT)
    @GetMapping("/application/{id}/export")
    public void appExport(@PathVariable("id") String id, HttpServletResponse response) throws IOException {
        exportService.appExport(id, response);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/application/{current}/{size}")
    public R<IPage<ApplicationListVO>> userApplications(@PathVariable("current") int current, @PathVariable("size") int size, ApplicationQuery query) {
        return R.data(applicationService.selectAppPage(current, size, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @GetMapping("/application/{id}")
    public R<ApplicationVO> getByAppId(@PathVariable("id") String id) {
        return R.data(applicationService.getDetail(id));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EDIT)
    @PutMapping("/application/{id}")
    public R<ApplicationDTO> updateByAppId(@PathVariable("id") String id, @RequestBody ApplicationDTO appDTO) {
        appDTO.setId(id);
        applicationService.updateAppById(appDTO);
        return R.data(appDTO);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EDIT)
    @PutMapping("/application/{id}/move/{folderId}")
    public R<Boolean> moveToFolder(@PathVariable("id") String id, @PathVariable("folderId") String folderId) {
        return R.status(applicationService.moveToFolder(id, folderId));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_DELETE)
    @DeleteMapping("/application/{id}")
    public R<Boolean> deleteByAppId(@PathVariable("id") String id) {
        return R.status(applicationService.deleteByAppId(id));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_BATCH_DELETE)
    @DeleteMapping("/application/batchDelete")
    public R<Boolean> delMulApplication(@RequestParam("idList") List<String> idList) {
        return R.status(applicationService.deleteBatch(idList));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EDIT)
    @PutMapping("/application/batch_clean_time")
    public R<Boolean> batchCleanTime(@Valid @RequestBody ApplicationBatchEditDTO dto) {
        return R.status(applicationService.batchCleanTime(dto));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @PostMapping("/application/{id}/play_demo_text")
    public ResponseEntity<byte[]> playDemoText(@PathVariable("id") String id, @RequestBody JSONObject data) {
        // 设置 HTTP 响应头
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("audio/wav"));
        return new ResponseEntity<>(applicationSpeechApi.playDemoText(data), headers, HttpStatus.OK);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @PostMapping("/application/{id}/text_to_speech")
    public ResponseEntity<byte[]> textToSpeech(@PathVariable("id") String id, @RequestBody JSONObject data) {
        // 设置 HTTP 响应头
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("audio/mp3"));
        return new ResponseEntity<>(applicationSpeechApi.textToSpeech(id, data, true), headers, HttpStatus.OK);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @PostMapping("/application/{id}/speech_to_text")
    public R<String> speechToText(@PathVariable("id") String id, MultipartFile file) throws IOException {
        return R.data(applicationSpeechApi.speechToText(id, file, true));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_EDIT)
    @PostMapping(path = "application/{id}/model/{modelId}/prompt_generate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<MessageDTO> promptGenerate(@PathVariable String id, @PathVariable String modelId, @Valid @RequestBody PromptGenerateDTO dto) {
        return applicationPromptService.promptGenerate(applicationService.getById(id), modelId, dto);
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/application_stats")
    public R<List<ApplicationStatisticsVO>> applicationStats(@PathVariable("id") String id, ChatQueryDTO query) {
        return R.data(applicationStatsService.applicationStats(id, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/application_token_usage/{current}/{size}")
    public R<IPage<ApplicationStatisticsVO>> getTokenUsage(@PathVariable("id") String id,
                                                           @PathVariable("current") int current,
                                                           @PathVariable("size") int size,
                                                           ChatQueryDTO query) {
        return R.data(applicationStatsService.getTokenUsage(id, current, size, query));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_READ)
    @GetMapping("/application/{id}/top_questions/{current}/{size}")
    public R<IPage<ApplicationStatisticsVO>> topQuestions(@PathVariable("id") String id,
                                                          @PathVariable("current") int current,
                                                          @PathVariable("size") int size,
                                                          ChatQueryDTO query) {
        return R.data(applicationStatsService.topQuestions(id, current, size, query));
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

    @SaCheckPerm(PermissionEnum.APPLICATION_READ)
    @PostMapping("/application/{id}/mcp_tools")
    public R<List<McpToolVO>> mcpTools(@PathVariable("id") String id, @RequestBody JSONObject mcpServers) {
        JSONObject mcpServersJson = JSONObject.parseObject(mcpServers.getString("mcpServers"));
        return R.data(toolApi.getMcpToolVos(mcpServersJson));
    }


}
