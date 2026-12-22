package com.maxkb4j.knowledge.permission;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.maxkb4j.core.support.AbstractResourcePermissionProvider;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.service.IFolderApi;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识库资源的权限查询实现。
 *
 * <p>实现 core 中的 {@link AbstractResourcePermissionProvider} 模板，
 * 由 system 模块在运行期注入，避免 system 模块反向编译依赖 knowledge。
 * 知识库无图标字段，iconField 保持默认 null（不查询该列，VO.icon 为空串）。
 *
 * @author tarzan
 */
@Service
@RequiredArgsConstructor
public class KnowledgeResourcePermissionProvider extends AbstractResourcePermissionProvider<KnowledgeEntity> {

    private final KnowledgeMapper knowledgeMapper;
    /**
     * 延迟解析 IFolderApi，避免 UserResourcePermissionServiceImpl → Provider → FolderServiceImpl → UserResourcePermissionServiceImpl 循环依赖。
     */
    private final ObjectProvider<IFolderApi> folderApiProvider;

    @Override
    public String supportType() {
        return AuthTargetType.KNOWLEDGE;
    }

    @Override
    protected KnowledgeMapper mapper() {
        return knowledgeMapper;
    }

    @Override
    protected SFunction<KnowledgeEntity, String> folderIdField() {
        return KnowledgeEntity::getFolderId;
    }

    @Override
    protected SFunction<KnowledgeEntity, String> nameField() {
        return KnowledgeEntity::getName;
    }

    @Override
    protected SFunction<KnowledgeEntity, String> idField() {
        return KnowledgeEntity::getId;
    }

    @Override
    protected List<FolderInfo> listFolders() {
        return folderApiProvider.getObject().listBySource(supportType()).stream()
                .map(folder -> new FolderInfo(folder.getId(), folder.getName(), folder.getParentId()))
                .toList();
    }
}
