package com.maxkb4j.tool.folder;

import com.maxkb4j.core.support.permission.DataPermissionScope;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.strategy.FolderResourceDeleter;
import com.maxkb4j.tool.entity.ToolEntity;
import com.maxkb4j.tool.service.ITooService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

/**
 * 工具资源的文件夹清理实现：删除文件夹下当前用户有管理权限的工具。
 *
 * @author tarzan
 */
@Component
@RequiredArgsConstructor
public class ToolFolderResourceDeleter implements FolderResourceDeleter {

    private final ITooService toolService;
    private final DataPermissionSupport dataPermissionSupport;

    @Override
    public String resourceType() {
        return AuthTargetType.TOOL;
    }

    @Override
    public void deleteByFolderId(String folderId) {
        DataPermissionScope scope = dataPermissionSupport.resolveManageScope(AuthTargetType.TOOL);
        if (scope.isEmptyResult()) {
            return;
        }
        List<String> toolIds = toolService.lambdaQuery()
                .select(ToolEntity::getId)
                .eq(ToolEntity::getFolderId, folderId)
                .list()
                .stream()
                .map(ToolEntity::getId)
                .toList();
        if (!scope.isAdmin()) {
            HashSet<String> manageableIds = new HashSet<>(scope.getTargetIds());
            toolIds = toolIds.stream().filter(manageableIds::contains).toList();
        }
        if (toolIds.isEmpty()) {
            return;
        }
        toolService.delMulApplication(toolIds);
    }
}
