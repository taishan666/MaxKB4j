package com.maxkb4j.application.permission;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.maxkb4j.application.entity.ApplicationEntity;
import com.maxkb4j.application.mapper.ApplicationMapper;
import com.maxkb4j.core.support.AbstractResourcePermissionProvider;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.service.IFolderApi;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 应用资源的权限查询实现。
 *
 * <p>实现 core 中的 {@link AbstractResourcePermissionProvider} 模板，
 * 由 system 模块在运行期注入，避免 system 模块反向编译依赖 application。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class ApplicationResourcePermissionProvider extends AbstractResourcePermissionProvider<ApplicationEntity> {

    private final ApplicationMapper applicationMapper;
    /**
     * 延迟解析 IFolderApi：FolderServiceImpl 依赖 IUserResourcePermissionApi，
     * 而本类作为 IResourcePermissionProvider 会被 UserResourcePermissionServiceImpl 构造期注入，
     * 直接注入会形成 UserResourcePermissionServiceImpl → Provider → FolderServiceImpl → UserResourcePermissionServiceImpl 循环依赖。
     */
    private final ObjectProvider<IFolderApi> folderApiProvider;

    @Override
    public String supportType() {
        return AuthTargetType.APPLICATION;
    }

    @Override
    protected ApplicationMapper mapper() {
        return applicationMapper;
    }

    @Override
    protected SFunction<ApplicationEntity, String> nameField() {
        return ApplicationEntity::getName;
    }

    @Override
    protected SFunction<ApplicationEntity, String> idField() {
        return ApplicationEntity::getId;
    }

    @Override
    protected SFunction<ApplicationEntity, String> iconField() {
        return ApplicationEntity::getIcon;
    }

    @Override
    protected SFunction<ApplicationEntity, String> folderIdField() {
        return ApplicationEntity::getFolderId;
    }

    @Override
    protected List<FolderInfo> listFolders() {
        return folderApiProvider.getObject().listBySource(supportType()).stream()
                .map(folder -> new FolderInfo(folder.getId(), folder.getName(), folder.getParentId()))
                .toList();
    }
}
