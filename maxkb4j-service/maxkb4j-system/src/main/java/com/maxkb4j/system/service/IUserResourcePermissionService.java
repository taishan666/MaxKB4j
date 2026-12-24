package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.entity.UserResourcePermissionEntity;
import com.maxkb4j.system.vo.ResourcePermissionUpdateVO;
import com.maxkb4j.system.vo.ResourcePermissionVO;
import com.maxkb4j.system.vo.ResourceUserPermissionVO;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import com.maxkb4j.user.service.IUserResourcePermissionApi;

import java.util.List;

/**
 * 用户资源权限服务「对内」接口：供 Controller 使用的完整服务契约。
 *
 * <p>与 {@link IUserResourcePermissionApi}（对外跨模块契约，位于 maxkb4j-user-api）区分。
 * 本接口位于 service 模块，可引用 service 模块类型，并继承 {@link IService}
 * 获得 MyBatis-Plus 通用方法，使 Controller 依赖抽象而非具体实现。</p>
 */
public interface IUserResourcePermissionService extends IUserResourcePermissionApi, IService<UserResourcePermissionEntity> {

    List<UserResourcePermissionVO> userResourcePermissionList(String userId, String type, String name, String[] permissions);

    List<ResourceUserPermissionVO> resourceUserPermissionList(String target, String type, String username, String nickname, String[] permissions);

    IPage<ResourceUserPermissionVO> resourceUserPermissionPage(String resourceId, String type, int current, int size, String nickname, String username, String[] permissions);

    boolean userPermissionUpdate(String userId, String resourceType, List<UserPermissionUpdateVO> list);

    boolean resourcePermissionUpdate(String resourceId, String resourceType, List<ResourcePermissionUpdateVO> list);

    List<ResourcePermissionVO> getByUserId(String userId);

    /**
     * 删除指定用户的全部资源权限记录（删除用户时清理，避免残留孤儿权限数据）。
     */
    void removeByUserIds(List<String> userIds);
}