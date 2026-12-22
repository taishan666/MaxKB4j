package com.maxkb4j.core.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.mp.base.BaseEntity;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 带文件夹结构的资源权限查询模板。
 *
 * <p>将「根目录 + 文件夹 + 资源」的组装逻辑收敛到 core，业务模块只需声明 mapper、
 * 字段引用与文件夹来源，不再重复构建 VO。文件夹来源通过 {@link FolderInfo} 抽象，
 * core 不依赖 system-api，避免底层模块反向依赖。
 *
 * @param <E> 资源实体类型
 * @author tarzan
 */
public abstract class AbstractResourcePermissionProvider<E extends BaseEntity> implements IResourcePermissionProvider {

    /**
     * 文件夹的最小视图，用于隔离 system-api 的 FolderVO，避免 core 反向依赖。
     */
    public record FolderInfo(String id, String name, String parentId) {
    }

    protected abstract BaseMapper<E> mapper();

    protected abstract SFunction<E, String> nameField();

    protected abstract SFunction<E, String> idField();

    /**
     * 资源图标字段；无图标字段返回 null，查询时不会 select 该列。
     */
    protected SFunction<E, String> iconField() {
        return null;
    }

    /**
     * 资源所属文件夹字段；无文件夹字段返回 null，VO.folderId 回退为默认文件夹 ID。
     */
    protected SFunction<E, String> folderIdField() {
        return null;
    }

    /**
     * 额外查询条件；默认无，子类按需覆写（如工具限定 scope）。
     */
    protected Consumer<LambdaQueryWrapper<E>> extraConditions() {
        return null;
    }

    /**
     * 当前资源类型下的文件夹列表，由业务模块从 IFolderApi 适配而来。
     */
    protected abstract List<FolderInfo> listFolders();

    @Override
    public List<UserResourcePermissionVO> listResource(String name,
                                                       Map<String, String> permissionMap,
                                                       Set<String> permissionFilter) {
        List<UserResourcePermissionVO> result = new ArrayList<>();
        result.add(buildRootFolder());
        listFolders().stream().map(e-> buildFolder(e,permissionMap.getOrDefault(e.id(), Permission.NOT_AUTH))).forEach(result::add);
        result.addAll(ResourcePermissionQuerySupport.listResource(
                mapper(), nameField(), idField(),
                name, iconField(), folderIdField(),
                permissionMap, permissionFilter, supportType(), extraConditions()));
        return result;
    }

    private UserResourcePermissionVO buildRootFolder() {
        UserResourcePermissionVO vo = new UserResourcePermissionVO();
        vo.setId(AppConst.DEFAULT_ID);
        vo.setName("根目录");
        vo.setFolderId(null);
        vo.setPermission(Permission.NOT_AUTH);
        vo.setResourceType("folder");
        vo.setWorkspaceId(AppConst.DEFAULT_ID);
        return vo;
    }

    private UserResourcePermissionVO buildFolder(FolderInfo folder,String permission) {
        UserResourcePermissionVO vo = new UserResourcePermissionVO();
        vo.setId(folder.id());
        vo.setName(folder.name());
        vo.setFolderId(folder.parentId());
        vo.setWorkspaceId(AppConst.DEFAULT_ID);
        vo.setPermission(permission);
        vo.setResourceType("folder");
        vo.setAuthTargetType(supportType());
        return vo;
    }
}
