package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.core.support.permission.DataPermissionScope;
import com.maxkb4j.core.support.permission.DataPermissionSupport;
import com.maxkb4j.system.dto.FolderVO;
import com.maxkb4j.system.entity.FolderEntity;
import com.maxkb4j.system.mapper.FolderMapper;
import com.maxkb4j.system.service.IFolderService;
import com.maxkb4j.system.strategy.FolderResourceDeleter;
import com.maxkb4j.user.service.IUserResourcePermissionApi;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service
public class FolderServiceImpl extends ServiceImpl<FolderMapper, FolderEntity> implements IFolderService {

    private static final int MAX_PARENT_DEPTH = 100;

    private final UserContext userContext;

    private final IUserResourcePermissionApi userResourcePermApi;

    private final DataPermissionSupport dataPermissionSupport;

    /**
     * 延迟解析各业务模块的文件夹资源清理实现，避免与业务模块服务形成构造期循环依赖。
     */
    private final ObjectProvider<FolderResourceDeleter> folderResourceDeleterProvider;

    public List<FolderVO> tree(String source) {
        FolderVO root = new FolderVO(AppConst.DEFAULT_ID, "");
        root.setChildren(new ArrayList<>());
        List<FolderVO> folders = listBySource(source);
        if (folders.isEmpty()) {
            return List.of(root);
        }

        Map<String, FolderVO> nodes = new LinkedHashMap<>();
        nodes.put(AppConst.DEFAULT_ID, root);
        for (FolderVO vo : folders) {
            nodes.put(vo.getId(), vo);
        }
        for (FolderVO vo : nodes.values()) {
            if (AppConst.DEFAULT_ID.equals(vo.getId())) {
                continue;
            }
            FolderVO parent = nodes.get(vo.getParentId());
            if (parent == null || parent == vo) {
                parent = root;
            }
            parent.getChildren().add(vo);
        }
        return List.of(root);
    }

    @Transactional(rollbackFor = Exception.class)
    public Boolean addFolder(String source, FolderVO folder) {
        if (StringUtils.isBlank(source) || folder == null || StringUtils.isBlank(folder.getName())) {
            throw new ApiException("common.illegal.argument");
        }
        String name = folder.getName().trim();
        String parentId = normalizeParentId(folder.getParentId());
        validateParent(source, null, parentId);
        if (existsSameName(source, null, parentId, name)) {
            throw new ApiException("folder.name.exists");
        }
        String userId = userContext.getUserId();
        FolderEntity entity = new FolderEntity();
        entity.setName(name);
        entity.setDesc("");
        entity.setSource(source);
        entity.setParentId(parentId);
        entity.setUserId(userId);
        this.save(entity);
        return  userResourcePermApi.ownerSave(source,entity.getId(),userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public Boolean updateFolder(String source, String id, FolderVO folder) {
        if (StringUtils.isBlank(source) || StringUtils.isBlank(id) || folder == null || StringUtils.isBlank(folder.getName())) {
            throw new ApiException("common.illegal.argument");
        }
        FolderEntity entity = getOwnedFolder(source, id);
        String name = folder.getName().trim();
        String parentId = normalizeParentId(folder.getParentId());
        validateParent(source, id, parentId);
        if (existsSameName(source, id, parentId, name)) {
            throw new ApiException("folder.name.exists");
        }
        entity.setName(name);
        entity.setParentId(parentId);
        return this.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteFolder(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ApiException("common.illegal.argument");
        }
        if (AppConst.DEFAULT_ID.equals(id)) {
            throw new ApiException("folder.delete.default.forbidden");
        }
        FolderEntity entity = getOwnedFolder(null, id);
        if (this.lambdaQuery().eq(FolderEntity::getParentId, id).exists()) {
            throw new ApiException("folder.delete.has.children");
        }
        // 先清理该文件夹下当前用户有管理权限的资源，避免文件夹删除后资源成为孤儿数据
        deleteFolderResources(entity.getSource(), id);
        this.removeById(entity.getId());
        return  userResourcePermApi.remove(entity.getSource(),id);
    }

    /**
     * 按文件夹所属资源类型分发到对应业务模块，删除该文件夹下当前用户有管理权限的资源。
     */
    private void deleteFolderResources(String source, String folderId) {
        folderResourceDeleterProvider.stream()
                .filter(deleter -> StringUtils.equals(deleter.resourceType(), source))
                .forEach(deleter -> deleter.deleteByFolderId(folderId));
    }

    @Override
    public List<FolderVO> listBySource(String source) {
        if (StringUtils.isBlank(source)) {
            return List.of();
        }
        // source 与 AuthTargetType 取值一致（APPLICATION/KNOWLEDGE/TOOL/MODEL），
        // 按当前登录用户的数据权限范围过滤文件夹
        DataPermissionScope scope = dataPermissionSupport.resolve(source);
        if (scope.isEmptyResult()) {
            return List.of();
        }
        List<FolderEntity> list = this.lambdaQuery()
                .eq(FolderEntity::getSource, source)
                .in(!scope.isAdmin(), FolderEntity::getId, scope.getTargetIds())
                .orderByAsc(FolderEntity::getCreateTime)
                .list();
        return list.stream().map(this::toVO).toList();
    }

    private FolderEntity getOwnedFolder(String source, String id) {
        LambdaQueryWrapper<FolderEntity> wrapper = Wrappers.<FolderEntity>lambdaQuery()
                .eq(FolderEntity::getId, id)
                .eq(StringUtils.isNotBlank(userContext.getUserId()), FolderEntity::getUserId, userContext.getUserId());
        if (StringUtils.isNotBlank(source)) {
            wrapper.eq(FolderEntity::getSource, source);
        }
        FolderEntity entity = this.getOne(wrapper);
        if (entity == null) {
            throw new ApiException("folder.not.exists");
        }
        return entity;
    }

    private void validateParent(String source, String folderId, String parentId) {
        if (AppConst.DEFAULT_ID.equals(parentId)) {
            return;
        }
        String current = parentId;
        for (int depth = 0; depth < MAX_PARENT_DEPTH && StringUtils.isNotBlank(current) && !AppConst.DEFAULT_ID.equals(current); depth++) {
            if (current.equals(folderId)) {
                throw new ApiException("folder.parent.invalid");
            }
            FolderEntity parent = this.lambdaQuery()
                    .eq(FolderEntity::getId, current)
                    .eq(FolderEntity::getSource, source)
                    .eq(StringUtils.isNotBlank(userContext.getUserId()), FolderEntity::getUserId, userContext.getUserId())
                    .one();
            if (parent == null) {
                throw new ApiException("folder.parent.not.exists");
            }
            current = parent.getParentId();
        }
        if (StringUtils.isNotBlank(current) && !AppConst.DEFAULT_ID.equals(current)) {
            throw new ApiException("folder.parent.invalid");
        }
    }

    private boolean existsSameName(String source, String excludeId, String parentId, String name) {
        LambdaQueryWrapper<FolderEntity> wrapper = Wrappers.<FolderEntity>lambdaQuery()
                .eq(FolderEntity::getSource, source)
                .eq(FolderEntity::getName, name)
                .ne(StringUtils.isNotBlank(excludeId), FolderEntity::getId, excludeId)
                .eq(StringUtils.isNotBlank(userContext.getUserId()), FolderEntity::getUserId, userContext.getUserId());
        if (AppConst.DEFAULT_ID.equals(parentId)) {
            wrapper.and(w -> w.isNull(FolderEntity::getParentId)
                    .or().eq(FolderEntity::getParentId, AppConst.DEFAULT_ID));
        } else {
            wrapper.eq(FolderEntity::getParentId, parentId);
        }
        return this.exists(wrapper);
    }

    private FolderVO toVO(FolderEntity entity) {
        FolderVO vo = new FolderVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setParentId(normalizeParentId(entity.getParentId()));
        vo.setWorkspaceId(AppConst.DEFAULT_ID);
        vo.setChildren(new ArrayList<>());
        return vo;
    }

    private String normalizeParentId(String parentId) {
        return StringUtils.isBlank(parentId) ? AppConst.DEFAULT_ID : parentId.trim();
    }
}
