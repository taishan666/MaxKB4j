package com.maxkb4j.tool.permission;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.maxkb4j.core.support.AbstractResourcePermissionProvider;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.service.IFolderApi;
import com.maxkb4j.tool.entity.ToolEntity;
import com.maxkb4j.tool.mapper.ToolMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.function.Consumer;

/**
 * 工具资源的权限查询实现。
 *
 * <p>实现 core 中的 {@link AbstractResourcePermissionProvider} 模板，
 * 由 system 模块在运行期注入，避免 system 模块反向编译依赖 tool。
 * 仅查询工作空间级（scope=WORKSPACE）工具。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ToolResourcePermissionProvider extends AbstractResourcePermissionProvider<ToolEntity> {

    private final ToolMapper toolMapper;
    /**
     * 延迟解析 IFolderApi，避免 UserResourcePermissionServiceImpl → Provider → FolderServiceImpl → UserResourcePermissionServiceImpl 循环依赖。
     */
    private final ObjectProvider<IFolderApi> folderApiProvider;

    @Override
    public String supportType() {
        return AuthTargetType.TOOL;
    }

    @Override
    protected ToolMapper mapper() {
        return toolMapper;
    }

    @Override
    protected SFunction<ToolEntity, String> nameField() {
        return ToolEntity::getName;
    }

    @Override
    protected SFunction<ToolEntity, String> idField() {
        return ToolEntity::getId;
    }

    @Override
    protected SFunction<ToolEntity, String> iconField() {
        return ToolEntity::getIcon;
    }

    @Override
    protected SFunction<ToolEntity, String> folderIdField() {
        return ToolEntity::getFolderId;
    }

    @Override
    protected Consumer<LambdaQueryWrapper<ToolEntity>> extraConditions() {
        return wrapper -> wrapper.eq(ToolEntity::getScope, "WORKSPACE");
    }

    @Override
    protected List<FolderInfo> listFolders() {
        return folderApiProvider.getObject().listBySource(supportType()).stream()
                .map(folder -> new FolderInfo(folder.getId(), folder.getName(), folder.getParentId()))
                .toList();
    }
}
