package com.maxkb4j.knowledge.folder;

import com.maxkb4j.core.support.permission.DataPermissionScope;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.service.IKnowledgeService;
import com.maxkb4j.system.constant.AuthTargetType;
import com.maxkb4j.system.strategy.FolderResourceDeleter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

/**
 * 知识库资源的文件夹清理实现：删除文件夹下当前用户有管理权限的知识库。
 *
 * @author tarzan
 */
@Component
@RequiredArgsConstructor
public class KnowledgeFolderResourceDeleter implements FolderResourceDeleter {

    private final IKnowledgeService knowledgeService;
    private final DataPermissionSupport dataPermissionSupport;

    @Override
    public String resourceType() {
        return AuthTargetType.KNOWLEDGE;
    }

    @Override
    public void deleteByFolderId(String folderId) {
        DataPermissionScope scope = dataPermissionSupport.resolveManageScope(AuthTargetType.KNOWLEDGE);
        if (scope.isEmptyResult()) {
            return;
        }
        List<String> knowledgeIds = knowledgeService.lambdaQuery()
                .select(KnowledgeEntity::getId)
                .eq(KnowledgeEntity::getFolderId, folderId)
                .list()
                .stream()
                .map(KnowledgeEntity::getId)
                .toList();
        if (!scope.isAdmin()) {
            HashSet<String> manageableIds = new HashSet<>(scope.getTargetIds());
            knowledgeIds = knowledgeIds.stream().filter(manageableIds::contains).toList();
        }
        if (knowledgeIds.isEmpty()) {
            return;
        }
        knowledgeService.delMulApplication(knowledgeIds);
    }
}
