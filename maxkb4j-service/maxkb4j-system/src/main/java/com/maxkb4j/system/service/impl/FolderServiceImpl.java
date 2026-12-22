package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.system.entity.FolderEntity;
import com.maxkb4j.system.mapper.FolderMapper;
import com.maxkb4j.system.service.IFolderService;
import com.maxkb4j.system.dto.FolderVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RequiredArgsConstructor
@Service
public class FolderServiceImpl extends ServiceImpl<FolderMapper, FolderEntity> implements IFolderService {

    private static final String DEFAULT_FOLDER_ID = "default";
    private static final String DEFAULT_WORKSPACE_ID = "default";
    private static final int MAX_PARENT_DEPTH = 100;

    private final UserContext userContext;

    public List<FolderVO> tree(String source) {
        FolderVO root = new FolderVO(DEFAULT_FOLDER_ID, "");
        root.setChildren(new ArrayList<>());
        List<FolderVO> folders = listBySource(source);
        if (folders.isEmpty()) {
            return List.of(root);
        }

        Map<String, FolderVO> nodes = new LinkedHashMap<>();
        nodes.put(DEFAULT_FOLDER_ID, root);
        for (FolderVO vo : folders) {
            nodes.put(vo.getId(), vo);
        }
        for (FolderVO vo : nodes.values()) {
            if (DEFAULT_FOLDER_ID.equals(vo.getId())) {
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

        FolderEntity entity = new FolderEntity();
        entity.setName(name);
        entity.setDesc(folder.getDesc() == null ? "" : folder.getDesc());
        entity.setSource(source);
        entity.setParentId(parentId);
        entity.setUserId(userContext.getUserId());
        return this.save(entity);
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
        entity.setDesc(folder.getDesc() == null ? "" : folder.getDesc());
        entity.setParentId(parentId);
        return this.updateById(entity);
    }

    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteFolder(String id) {
        if (StringUtils.isBlank(id)) {
            throw new ApiException("common.illegal.argument");
        }
        if (DEFAULT_FOLDER_ID.equals(id)) {
            throw new ApiException("folder.delete.default.forbidden");
        }
        FolderEntity entity = getOwnedFolder(null, id);
        if (this.lambdaQuery().eq(FolderEntity::getParentId, id).exists()) {
            throw new ApiException("folder.delete.has.children");
        }
        return this.removeById(entity.getId());
    }

    @Override
    public List<FolderVO> listBySource(String source) {
        if (StringUtils.isBlank(source)) {
            return List.of();
        }
        List<FolderEntity> list= this.lambdaQuery()
                .eq(FolderEntity::getSource, source)
                .eq(StringUtils.isNotBlank(userContext.getUserId()), FolderEntity::getUserId, userContext.getUserId())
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
        if (DEFAULT_FOLDER_ID.equals(parentId)) {
            return;
        }
        String current = parentId;
        for (int depth = 0; depth < MAX_PARENT_DEPTH && StringUtils.isNotBlank(current) && !DEFAULT_FOLDER_ID.equals(current); depth++) {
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
        if (StringUtils.isNotBlank(current) && !DEFAULT_FOLDER_ID.equals(current)) {
            throw new ApiException("folder.parent.invalid");
        }
    }

    private boolean existsSameName(String source, String excludeId, String parentId, String name) {
        LambdaQueryWrapper<FolderEntity> wrapper = Wrappers.<FolderEntity>lambdaQuery()
                .eq(FolderEntity::getSource, source)
                .eq(FolderEntity::getName, name)
                .ne(StringUtils.isNotBlank(excludeId), FolderEntity::getId, excludeId)
                .eq(StringUtils.isNotBlank(userContext.getUserId()), FolderEntity::getUserId, userContext.getUserId());
        if (DEFAULT_FOLDER_ID.equals(parentId)) {
            wrapper.and(w -> w.isNull(FolderEntity::getParentId)
                    .or().eq(FolderEntity::getParentId, DEFAULT_FOLDER_ID));
        } else {
            wrapper.eq(FolderEntity::getParentId, parentId);
        }
        return this.exists(wrapper);
    }

    private FolderVO toVO(FolderEntity entity) {
        FolderVO vo = new FolderVO();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setDesc(entity.getDesc() == null ? "" : entity.getDesc());
        vo.setParentId(normalizeParentId(entity.getParentId()));
        vo.setWorkspaceId(DEFAULT_WORKSPACE_ID);
        vo.setChildren(new ArrayList<>());
        return vo;
    }

    private String normalizeParentId(String parentId) {
        return StringUtils.isBlank(parentId) ? DEFAULT_FOLDER_ID : parentId.trim();
    }
}
