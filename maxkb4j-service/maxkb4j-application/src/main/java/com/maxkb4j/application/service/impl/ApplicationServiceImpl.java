package com.maxkb4j.application.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.entity.ApplicationAccessTokenEntity;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.entity.ApplicationVersionEntity;
import com.maxkb4j.application.enums.AppType;
import com.maxkb4j.application.mapper.ApplicationMapper;
import com.maxkb4j.application.service.*;
import com.maxkb4j.application.util.WorkFlowNodes;
import com.maxkb4j.application.vo.ApplicationListVO;
import com.maxkb4j.application.vo.ApplicationProfileVO;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.mp.entity.KnowledgeSetting;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.tool.dto.ToolDTO;
import com.maxkb4j.user.service.IUserApi;
import com.maxkb4j.user.service.IUserResourcePermissionApi;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 应用服务实现：聚焦应用自身的增删改查、发布与详情查询编排。
 * <p>
 * MK 模板导入、详情组装、发布缓存与级联删除等职责已分别抽离至
 * {@link ApplicationMkImportService}、{@link ApplicationDetailAssembler}、
 * {@link PublishedApplicationCache} 与 {@link ApplicationCascadeDeleteService}。
 *
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@Service
@RequiredArgsConstructor
public class ApplicationServiceImpl extends ServiceImpl<ApplicationMapper, ApplicationEntity> implements IApplicationService {

    /**
     * 新建应用时的默认对话轮数
     */
    private static final int DEFAULT_DIALOGUE_NUMBER = 1;

    /**
     * 新建应用时的默认对话记录清理天数
     */
    private static final int DEFAULT_CLEAN_TIME = 365;

    private final UserContext userContext;
    private final IUserApi userApi;
    private final IApplicationAccessTokenService accessTokenService;
    private final ApplicationVersionService applicationVersionService;
    private final IUserResourcePermissionApi userResourcePermissionApi;
    private final DataPermissionSupport dataPermissionSupport;
    private final ApplicationResourceMappingService applicationResourceMappingService;
    private final ApplicationMkImportService mkImportService;
    private final ApplicationDetailAssembler detailAssembler;
    private final PublishedApplicationCache publishedApplicationCache;
    private final ApplicationCascadeDeleteService cascadeDeleteService;
    private final ApplicationModelService applicationModelService;



    private static String getTemplateDownloadUrl(JSONObject workFlowTemplate) {
        return workFlowTemplate == null ? null : workFlowTemplate.getString("downloadUrl");
    }

    @Override
    public IPage<ApplicationListVO> selectAppPage(int page, int size, ApplicationQuery query) {
        dataPermissionSupport.fill(query, AuthTargetType.APPLICATION);
        IPage<ApplicationListVO> result = baseMapper.pageList(new Page<>(page, size), query);
        result.getRecords().forEach(item -> item.setWorkspaceId(AppConst.DEFAULT_ID));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByAppId(String appId) {
        cascadeDeleteService.deleteRelatedResources(appId);
        publishedApplicationCache.invalidate(appId);
        return this.removeById(appId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<String> idList) {
        if (CollectionUtils.isEmpty(idList)) {
            return true;
        }
        dataPermissionSupport.checkManagePermission(AuthTargetType.APPLICATION, idList);
        // 逐个删除，每个 deleteByAppId 都在同一个事务中
        // 通过注入自身的代理（this）调用，确保 @Transactional 生效
        for (String id : idList) {
            this.deleteByAppId(id);
        }
        return true;
    }

    @Override
    public boolean batchCleanTime(ApplicationBatchEditDTO dto) {
        List<String> idList = dto.getIdList();
        if (CollectionUtils.isEmpty(idList)) {
            return true;
        }
        dataPermissionSupport.checkManagePermission(AuthTargetType.APPLICATION, idList);
        return this.lambdaUpdate().set(ApplicationEntity::getCleanTime, dto.getCleanTime()).in(ApplicationEntity::getId, idList).update();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationVO createApp(ApplicationDTO application) {
        String downloadUrl = getTemplateDownloadUrl(application.getWorkFlowTemplate());
        if (StringUtils.isNotBlank(downloadUrl)) {
            return createAppFromTemplate(downloadUrl, application);
        }
        syncToBaseNode(application.getType(), application.getWorkFlow(), application.getName(), application.getDesc());
        applyCreateDefaults(application);
        this.saveOrUpdateApp(application);
        applicationResourceMappingService.saveResourceMappings(application);
        return BeanUtil.copy(application, ApplicationVO.class);
    }

    @Transactional(rollbackFor = Exception.class)
    protected ApplicationVO createAppFromTemplate(String downloadUrl, ApplicationDTO dto) {
        MaxKb4J maxKb4j = mkImportService.loadClasspathTemplate(downloadUrl);
        ApplicationEntity app = maxKb4j.getApplication();
        app.setId(null);
        app.setName(dto.getName());
        app.setDesc(dto.getDesc());
        syncToBaseNode(app.getType(), app.getWorkFlow(), dto.getName(), dto.getDesc());
        if (StringUtils.isNotBlank(dto.getIcon())) {
            app.setIcon(dto.getIcon());
        }
        this.upsertMk(app,maxKb4j.getToolList());
        applicationResourceMappingService.saveResourceMappings(app);
        return BeanUtil.copy(app, ApplicationVO.class);
    }

    /**
     * 新建应用时填充默认值，避免前端缺省字段导致持久化异常。
     */
    private void applyCreateDefaults(ApplicationDTO application) {
        application.setUserId(userContext.getUserId());
        application.setTtsModelParamsSetting(new JSONObject());
        application.setFileUploadSetting(new JSONObject());
        application.setKnowledgeSetting(new KnowledgeSetting());
        application.setModelSetting(new LlmModelSetting());
        application.setModelParamsSetting(new JSONObject());
        application.setTtsType("");
        application.setCleanTime(DEFAULT_CLEAN_TIME);
        application.setDialogueNumber(application.getDialogueNumber() == null ? DEFAULT_DIALOGUE_NUMBER : application.getDialogueNumber());
        application.setWorkFlow(application.getWorkFlow() == null ? new JSONObject() : application.getWorkFlow());
        application.setToolIds(new ArrayList<>());
        application.setKnowledgeIds(new ArrayList<>());
        application.setApplicationIds(new ArrayList<>());
    }

    /**
     * 将应用名称与描述回写至工作流基础节点，保证基础节点与应用基础信息一致。
     */
    private void syncToBaseNode(String type, JSONObject workFlow, String name, String desc) {
        if (!AppType.WORK_FLOW.name().equals(type)) {
            return;
        }
        JSONObject nodeData = WorkFlowNodes.getNodeData(WorkFlowNodes.findBaseNode(workFlow));
        if (nodeData == null) {
            return;
        }
        nodeData.put("name", name);
        nodeData.put("desc", desc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean upsertMk(ApplicationEntity app, List<ToolDTO> toolList) {
        mkImportService.normalizeForImport(app, toolList);
        boolean result = this.saveOrUpdateApp(app);
        publishedApplicationCache.invalidate(app.getId());
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    protected boolean saveOrUpdateApp(ApplicationEntity application) {
        applicationModelService.normalizeAppModels(application);
        if (application.getId() == null) {
            if (StringUtils.isBlank(application.getFolderId())) {
                application.setFolderId(AppConst.DEFAULT_ID);
            }
            if (StringUtils.isBlank(application.getIcon())) {
                application.setIcon("./favicon.ico");
            }
            this.save(application);
            ApplicationAccessTokenEntity accessToken = ApplicationAccessTokenEntity.createDefault();
            accessToken.setApplicationId(application.getId());
            accessToken.setLanguage(userApi.getLanguage(application.getUserId()));
            accessTokenService.save(accessToken);
            return userResourcePermissionApi.ownerSave(AuthTargetType.APPLICATION, application.getId(), application.getUserId());
        }
        return this.updateById(application);
    }

    @Override
    public ApplicationProfileVO appProfile(String appId) {
        ApplicationVO draft = this.getDetail(appId);
        if (draft == null || !Boolean.TRUE.equals(draft.getIsPublish())) {
            return null;
        }
        ApplicationProfileVO profileVO = BeanUtil.copy(draft, ApplicationProfileVO.class);
        ApplicationAccessTokenDTO appAccessToken = accessTokenService.getByAppId(appId);
        if (appAccessToken != null) {
            profileVO.setLanguage(appAccessToken.getLanguage());
            profileVO.setShowSource(appAccessToken.getShowSource());
            profileVO.setShowExec(appAccessToken.getShowExec());
        }
        return profileVO;
    }

    @Override
    public ApplicationVO getAppDetail(String appId, boolean debug) {
        if (debug) {
            return this.getDetail(appId);
        }
        return publishedApplicationCache.get(appId);
    }

    @Override
    public ApplicationSimple getAppSimpleById(String appId) {
        ApplicationEntity app = this.lambdaQuery()
                .select(ApplicationEntity::getId, ApplicationEntity::getName, ApplicationEntity::getDesc, ApplicationEntity::getIcon)
                .eq(ApplicationEntity::getId, appId).one();
        return BeanUtil.copy(app, ApplicationSimple.class);
    }

    @Override
    public List<ApplicationSimple> listAppSimpleByIds(List<String> applicationIds) {
        LambdaQueryWrapper<ApplicationEntity> wrapper = Wrappers.lambdaQuery(ApplicationEntity.class)
                .select(ApplicationEntity::getId, ApplicationEntity::getName, ApplicationEntity::getDesc, ApplicationEntity::getIcon)
                .in(ApplicationEntity::getId, applicationIds);
        List<ApplicationEntity> list = this.list(wrapper);
        return BeanUtil.copyList(list, ApplicationSimple.class);
    }

    @Override
    public ApplicationVO getDtoById(String id) {
        return BeanUtil.copy(this.getById(id), ApplicationVO.class);
    }

    @Override
    public List<ApplicationVO> listDtoByIds(List<String> ids) {
        return BeanUtil.copyList(this.listByIds(ids), ApplicationVO.class);
    }

    @Override
    public List<Map<String, Object>> listMapsByIds(List<String> ids) {
        return this.listMaps(new LambdaQueryWrapper<ApplicationEntity>().in(ApplicationEntity::getId, ids));
    }

    @Override
    public ApplicationVO getDetail(String id) {
        ApplicationEntity entity = this.getById(id);
        if (entity == null) {
            return null;
        }
        return detailAssembler.wrap(BeanUtil.copy(entity, ApplicationVO.class));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateAppById(ApplicationDTO appDTO) {
        String downloadUrl = getTemplateDownloadUrl(appDTO.getWorkFlowTemplate());
        if (StringUtils.isNotBlank(downloadUrl)) {
            updateAppFromTemplate(downloadUrl, appDTO);
            return;
        }
        syncFromBaseNode(appDTO);
        applicationResourceMappingService.saveResourceMappings(appDTO);
        publishedApplicationCache.invalidate(appDTO.getId());
        ApplicationEntity entity = BeanUtil.copy(appDTO, ApplicationEntity.class);
        applicationModelService.normalizeAppModels(entity);
        this.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    protected Boolean updateAppFromTemplate(String downloadUrl, ApplicationDTO appDTO) {
        MaxKb4J maxKb4j = mkImportService.loadClasspathTemplate(downloadUrl);
        ApplicationEntity app = maxKb4j.getApplication();
        app.setId(appDTO.getId());
        boolean status = this.upsertMk(app, maxKb4j.getToolList());
        applicationResourceMappingService.saveResourceMappings(app);
        return status;
    }

    /**
     * 从工作流基础节点同步应用基础配置。
     */
    private void syncFromBaseNode(ApplicationDTO appDTO) {
        JSONObject baseNode = WorkFlowNodes.findBaseNode(appDTO.getWorkFlow());
        if (baseNode == null) {
            return;
        }
        JSONObject nodeData = WorkFlowNodes.getNodeData(baseNode);
        if (nodeData == null) {
            return;
        }
        appDTO.setName(nodeData.getString("name"));
        appDTO.setDesc(nodeData.getString("desc"));
        appDTO.setPrologue(nodeData.getString("prologue"));
        appDTO.setFileUploadEnable(nodeData.getBooleanValue("fileUploadEnable"));
        appDTO.setFileUploadSetting(nodeData.getJSONObject("fileUploadSetting"));
        appDTO.setTtsType(nodeData.getString("ttsType"));
        appDTO.setTtsModelEnable(nodeData.getBooleanValue("ttsModelEnable"));
        appDTO.setTtsModelId(nodeData.getString("ttsModelId"));
        appDTO.setTtsModelParamsSetting(nodeData.getJSONObject("ttsModelParamsSetting"));
        appDTO.setTtsAutoplay(nodeData.getBooleanValue("ttsAutoplay"));
        appDTO.setSttModelEnable(nodeData.getBooleanValue("sttModelEnable"));
        appDTO.setSttModelId(nodeData.getString("sttModelId"));
        appDTO.setSttAutoSend(nodeData.getBooleanValue("sttAutoSend"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationEntity publish(String id, PublishDTO dto) {
        ApplicationEntity application = this.getById(id);
        if (application == null) {
            return null;
        }
        application.setIsPublish(true);
        application.setPublishTime(new Date());
        this.updateById(application);
        applicationVersionService.save(buildVersion(application,dto));
        publishedApplicationCache.invalidate(id);
        return application;
    }

    private ApplicationVersionEntity buildVersion(ApplicationEntity application,PublishDTO dto) {
        ApplicationVersionEntity entity = BeanUtil.copy(application, ApplicationVersionEntity.class);
        entity.setId(null);
        entity.setApplicationId(application.getId());
        entity.setApplicationName(application.getName());
        entity.setName(dto.getPublishName());
        String userId = userContext.getUserId();
        entity.setPublishUserId(userId);
        entity.setPublishUserName(userApi.getUsername(userId));
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationVO portalUp(String id) {
        ApplicationEntity application = this.getById(id);
        if (application == null) {
            throw new ApiException("application.not.found");
        }
        if (!Boolean.TRUE.equals(application.getIsPublish())) {
            throw new ApiException("application.portal.up.not.published");
        }
        application.setIsPortal(true);
        this.updateById(application);
        publishedApplicationCache.invalidate(id);
        return getDetail(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationVO portalDown(String id) {
        ApplicationEntity application = this.getById(id);
        if (application == null) {
            throw new ApiException("application.not.found");
        }
        application.setIsPortal(false);
        this.updateById(application);
        publishedApplicationCache.invalidate(id);
        return getDetail(id);
    }

    @Override
    public List<ApplicationListVO> listApps(String folderId) {
        ApplicationQuery query = new ApplicationQuery();
        query.setFolderId(folderId);
        dataPermissionSupport.fill(query, AuthTargetType.APPLICATION);
        return baseMapper.listApps(query);
    }

    @Override
    public boolean moveToFolder(String appId, String folderId) {
        if (StringUtils.isBlank(folderId)) {
            throw new ApiException("common.illegal.argument");
        }
        dataPermissionSupport.checkManagePermission(AuthTargetType.APPLICATION, List.of(appId));
        return this.lambdaUpdate()
                .set(ApplicationEntity::getFolderId, folderId)
                .eq(ApplicationEntity::getId, appId)
                .update();
    }
}
