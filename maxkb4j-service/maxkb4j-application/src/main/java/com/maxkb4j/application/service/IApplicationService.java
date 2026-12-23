package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.application.dto.*;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.vo.ApplicationListVO;
import com.maxkb4j.application.vo.ApplicationVO;
import com.maxkb4j.tool.dto.ToolDTO;
import jakarta.validation.Valid;

import java.util.List;

/**
 * 应用服务「对内」接口：供 Controller 使用的完整服务契约。
 * 与 {@link IApplicationApi}（对外跨模块契约，位于 maxkb4j-application-api）区分。
 */
public interface IApplicationService extends IApplicationApi, IService<ApplicationEntity> {

    IPage<ApplicationListVO> selectAppPage(int page, int size, ApplicationQuery query);

    boolean deleteByAppId(String appId);

    ApplicationVO createApp(ApplicationDTO application);

    /**
     * 导入/更新 .mk 文件解析出的应用与工具。
     */
    boolean upsertMk(ApplicationEntity app, List<ToolDTO> toolList);

    ApplicationVO getDetail(String id);

    ApplicationVO getAppDetail(String appId, boolean debug);

    void updateAppById(ApplicationDTO appDTO);

    ApplicationEntity publish(String id, PublishDTO dto);

    /**
     * 将已发布应用上架到门户。
     *
     * @param id 应用 ID
     * @return 上架后的应用详情
     */
    ApplicationVO portalUp(String id);

    /**
     * 从门户下架应用。
     *
     * @param id 应用 ID
     * @return 下架后的应用详情
     */
    ApplicationVO portalDown(String id);

    List<ApplicationListVO> listApps(String folderId);

    /**
     * 将应用移动到指定文件夹。
     *
     * @param appId    应用 ID
     * @param folderId 目标文件夹 ID
     */
    boolean moveToFolder(String appId, String folderId);

    boolean deleteBatch(List<String> idList);

    boolean batchCleanTime(@Valid ApplicationBatchEditDTO dto);

    List<ApplicationSimple> listAppSimpleByIds(List<String> applicationIds);
}