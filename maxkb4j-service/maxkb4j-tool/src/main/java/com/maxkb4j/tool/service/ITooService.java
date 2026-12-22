package com.maxkb4j.tool.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.tool.dto.ToolQuery;
import com.maxkb4j.tool.entity.ToolEntity;
import com.maxkb4j.tool.vo.SkillFileVO;
import com.maxkb4j.tool.vo.ToolCardVO;
import com.maxkb4j.tool.vo.ToolItemVO;
import com.maxkb4j.tool.vo.ToolListVO;
import com.maxkb4j.tool.vo.ToolVO;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 工具服务「对内」接口：供 Controller 使用的完整服务契约。
 *
 * <p>与 {@link IToolApi}（对外跨模块契约，位于 maxkb4j-tool-api）区分。
 * 本接口位于 service 模块，可引用 {@link ToolEntity} 等 service 模块类型，
 * 并继承 {@link IService} 获得 MyBatis-Plus 通用方法，使 Controller 依赖抽象而非具体实现。</p>
 */
public interface ITooService extends IToolApi, IService<ToolEntity> {

    IPage<ToolCardVO> pageList(int current, int size, ToolQuery query);

    boolean saveTool(ToolEntity entity);

    boolean mcpServerConfigValid(ToolEntity entity);

    void toolExport(String id, HttpServletResponse response);

    boolean toolImport(MultipartFile file, String folderId);

    boolean testConnection(String code);

    /**
     * 将工具移动到指定文件夹。
     *
     * @param toolId   工具 ID
     * @param folderId 目标文件夹 ID
     */
    boolean moveToFolder(String toolId, String folderId);

    boolean removeToolById(String id);

    List<ToolItemVO> listTools(String folderId, String scope, String[] toolTypeList);

    List<ToolListVO> toolList(String scope, String toolType);

    ToolVO updateTool(ToolEntity dto) throws IOException;

    ToolVO getVoById(String id);

    SkillFileVO uploadSkillFile(MultipartFile file) throws IOException;

    Boolean delMulApplication(List<String> idList);
}