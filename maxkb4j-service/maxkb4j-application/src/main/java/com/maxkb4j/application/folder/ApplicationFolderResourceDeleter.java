package com.maxkb4j.application.folder;

import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.service.IApplicationService;
import com.maxkb4j.core.support.permission.DataPermissionScope;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.strategy.FolderResourceDeleter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

/**
 * 应用资源的文件夹清理实现：删除文件夹下当前用户有管理权限的应用。
 *
 * @author tarzan
 */
@Component
@RequiredArgsConstructor
public class ApplicationFolderResourceDeleter implements FolderResourceDeleter {

    private final IApplicationService applicationService;
    private final DataPermissionSupport dataPermissionSupport;

    @Override
    public String resourceType() {
        return AuthTargetType.APPLICATION;
    }

    @Override
    public void deleteByFolderId(String folderId) {
        DataPermissionScope scope = dataPermissionSupport.resolveManageScope(AuthTargetType.APPLICATION);
        if (scope.isEmptyResult()) {
            return;
        }
        List<String> appIds = applicationService.lambdaQuery()
                .select(ApplicationEntity::getId)
                .eq(ApplicationEntity::getFolderId, folderId)
                .list()
                .stream()
                .map(ApplicationEntity::getId)
                .toList();
        if (!scope.isAdmin()) {
            HashSet<String> manageableIds = new HashSet<>(scope.getTargetIds());
            appIds = appIds.stream().filter(manageableIds::contains).toList();
        }
        if (appIds.isEmpty()) {
            return;
        }
        applicationService.deleteBatch(appIds);
    }
}
