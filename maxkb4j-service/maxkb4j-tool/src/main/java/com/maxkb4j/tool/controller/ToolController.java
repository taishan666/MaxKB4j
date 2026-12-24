package com.maxkb4j.tool.controller;

import com.alibaba.fastjson.JSONException;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.common.annotation.RateLimit;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.domain.dto.MessageDTO;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.enums.RateLimitKeyType;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.common.util.IoUtil;
import com.maxkb4j.tool.consts.ToolConstants;
import com.maxkb4j.tool.dto.*;
import com.maxkb4j.tool.entity.ToolEntity;
import com.maxkb4j.tool.service.IToolExecuteService;
import com.maxkb4j.tool.service.ITooService;
import com.maxkb4j.tool.service.ToolCodeGenerateService;
import com.maxkb4j.tool.vo.*;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.MediaType;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * @author tarzan
 * @date 2025-01-25 22:00:45
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
@Slf4j
public class ToolController {

    private final ITooService toolService;
    private final IToolExecuteService toolExecuteService;
    private final ToolCodeGenerateService toolCodeGenerateService;
    private final UserContext userContext;

    @SaCheckPerm(PermissionEnum.TOOL_READ)
    @GetMapping("/tool/{current}/{size}")
    public R<IPage<ToolCardVO>> page(@PathVariable int current, @PathVariable int size, ToolQuery query) {
        return R.data(toolService.pageList(current, size, query));
    }

    @SaCheckPerm(PermissionEnum.TOOL_READ)
    @GetMapping("/tool")
    public R<Map<String, List<ToolItemVO>>> tools(String folderId, String[] toolTypeList) {
        return R.data(Map.of("folders", List.of(), "tools", toolService.listTools(folderId, ToolConstants.Scope.WORKSPACE, toolTypeList)));
    }

    @SaCheckPerm(PermissionEnum.TOOL_READ)
    @GetMapping("/tool/tool_list")
    public R<Map<String, List<ToolListVO>>> toolList(String scope, String toolType) {
        return R.data(Map.of("shared_tools", List.of(), "tools", toolService.toolList(scope, toolType)));
    }

    private static final String TEMPLATE_LOCATION_PREFIX = "templates/tool/";

    @RateLimit(limit = 5, window = 10, keyType = RateLimitKeyType.USER)
    @SaCheckPerm(PermissionEnum.TOOL_CREATE)
    @PostMapping("/tool/{templateId}/add_store_tool")
    public R<ToolVO> addStoreTool(@PathVariable String templateId, @RequestBody ToolStoreDTO dto) {
        ToolEntity entity = BeanUtil.copy(dto, ToolEntity.class);
        entity.setId(null);
        entity.setTemplateId(templateId);
        entity.setScope(ToolConstants.Scope.WORKSPACE);
        if (StringUtils.isBlank(entity.getFolderId())) {
            entity.setFolderId(AppConst.DEFAULT_ID);
        }
        String downloadUrl = dto.getDownloadUrl();
        if (StringUtils.isNotBlank(downloadUrl)) {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource resource = resolver.getResource(TEMPLATE_LOCATION_PREFIX + downloadUrl);
            try (InputStream is = resource.getInputStream()) {
                String text = IoUtil.readToString(is, StandardCharsets.UTF_8);
                if (text.trim().isEmpty()) {
                    throw new IllegalArgumentException("输入内容为空");
                }
                try {
                    entity= JSONObject.parseObject(text, ToolEntity.class);
                } catch (JSONException e) {
                    throw new IllegalArgumentException("JSON 格式无效: " + e.getMessage(), e);
                } catch (Exception e) {
                    throw new RuntimeException("解析 JSON 时发生未知错误", e);
                }
            } catch (IOException e) {
                throw new IllegalArgumentException("无法读取资源: " + resource, e);
            }
        }
        Date now = new Date();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        entity.setIsActive(false);
        entity.setUserId(userContext.getUserId());
        toolService.saveTool(entity);
        return R.data(BeanUtil.copy(entity, ToolVO.class));
    }

    @RateLimit(limit = 5, window = 10, keyType = RateLimitKeyType.USER)
    @SaCheckPerm(PermissionEnum.TOOL_CREATE)
    @PostMapping("/tool")
    public R<ToolVO> toolLib(@RequestBody ToolSaveDTO dto) {
        String userId= userContext.getUserId();
        ToolEntity entity = BeanUtil.copy(dto, ToolEntity.class);
        entity.setIsActive(true);
        if (StringUtils.isBlank(entity.getToolType())) {
            entity.setToolType(ToolConstants.ToolType.CUSTOM);
        }
        if (StringUtils.isBlank(entity.getFolderId())) {
            entity.setFolderId(AppConst.DEFAULT_ID);
        }
        if(CollectionUtils.isEmpty(dto.getInputFieldList())){
            entity.setInputFieldList(List.of());
        }
        entity.setUserId(userId);
        entity.setScope("WORKSPACE");
        if (toolService.mcpServerConfigValid(entity)) {
            toolService.saveTool(entity);
        } else {
            return R.fail(I18nUtil.get("tool.config.invalid"));
        }
        return R.data(BeanUtil.copy(entity, ToolVO.class));
    }

    @SaCheckPerm(PermissionEnum.TOOL_DEBUG)
    @PostMapping("/tool/debug")
    public R<Object> debug(@Valid @RequestBody ToolDebugDTO dto) throws IOException {
        return R.data(toolExecuteService.httpOrCodeExecute(dto.getToolType(), dto.getCode(), dto.getInitParams(), dto.getDebugFieldList()));
    }

    @SaCheckPerm(PermissionEnum.TOOL_READ)
    @GetMapping("/tool/{id}")
    public R<ToolVO> get(@PathVariable String id) {
        return R.data(toolService.getVoById(id));
    }

    @SaCheckPerm(PermissionEnum.TOOL_EDIT)
    @PutMapping("/tool/{id}")
    public R<ToolVO> tool(@PathVariable String id, @RequestBody ToolSaveDTO dto) throws IOException {
        ToolEntity entity = BeanUtil.copy(dto, ToolEntity.class);
        entity.setId(id);
        if (toolService.mcpServerConfigValid(entity)) {
            return R.data(toolService.updateTool(entity));
        } else {
            return R.fail(I18nUtil.get("tool.config.invalid"));
        }
    }

    @SaCheckPerm(PermissionEnum.TOOL_EDIT)
    @PutMapping("/tool/{id}/move/{folderId}")
    public R<Boolean> moveToFolder(@PathVariable("id") String id, @PathVariable("folderId") String folderId) {
        return R.status(toolService.moveToFolder(id, folderId));
    }

    @SaCheckPerm(PermissionEnum.TOOL_DELETE)
    @DeleteMapping("/tool/{id}")
    public R<Boolean> tool(@PathVariable String id) {
        return R.status(toolService.removeToolById(id));
    }

    @SaCheckPerm(PermissionEnum.TOOL_BATCH_DELETE)
    @PutMapping("/tool/batch_delete")
    public R<Boolean> delMulTool(@RequestBody List<String> idList) {
        return R.status(toolService.delMulApplication(idList));
    }

    @PostMapping("/tool/pylint")
    public R<List<ToolVO>> pylint() {
        return R.data(Collections.emptyList());
    }

    @SaCheckPerm(PermissionEnum.TOOL_EXPORT)
    @GetMapping("/tool/{id}/export")
    public void toolExport(@PathVariable("id") String id, HttpServletResponse response) {
        toolService.toolExport(id, response);
    }

    @SaCheckPerm(PermissionEnum.TOOL_IMPORT)
    @PostMapping("/tool/import")
    public R<Boolean> toolImport(MultipartFile file, String folderId) {
        return R.status(toolService.toolImport(file, folderId));
    }

    @SaCheckPerm(PermissionEnum.TOOL_EDIT)
    @PostMapping("/tool/test_connection")
    public R<Boolean> testConnection(@RequestBody ToolConnectionTestDTO dto) {
        return R.status(toolService.testConnection(dto.getCode()));
    }

    @SaCheckPerm(PermissionEnum.TOOL_EDIT)
    @PutMapping("/tool/upload_skill_file")
    public R<String> uploadSkillFile(MultipartFile file) throws IOException {
        return R.data(toolService.uploadSkillFile(file).getFileId());
    }

    @SaCheckPerm(PermissionEnum.TOOL_EDIT)
    @PostMapping(path = "/tool/generateCode", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<MessageDTO> generateCode(@RequestBody @Valid GenerateCodeDTO dto) {
        return toolCodeGenerateService.generateCode(dto);
    }


}
