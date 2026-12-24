package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.core.support.vo.UserGroupResourceAuthVO;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.dto.UserGroupResourceAuthDTO;
import com.maxkb4j.system.dto.UserResourceAuthDTO;
import com.maxkb4j.system.entity.UserGroupResourcePermissionEntity;
import com.maxkb4j.system.vo.ResourcePermissionVO;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionUpdateVO;
import com.maxkb4j.system.vo.ResourceUserGroupPermissionVO;
import com.maxkb4j.system.vo.ResourceUserGroupUserAuthVO;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;
import com.maxkb4j.user.service.IUserGroupResourcePermissionApi;

import java.util.List;

public interface IUserGroupResourcePermissionService extends IUserGroupResourcePermissionApi,IService<UserGroupResourcePermissionEntity> {

    List<UserResourcePermissionVO> userGroupResourcePermissionList(String groupId, String type, String name, String[] permissions);

    Boolean userGroupPermissionUpdate(String groupId, String type, List<UserPermissionUpdateVO> list);

    List<ResourceUserGroupPermissionVO> resourceUserGroupPermissionList(String target, String type, String name, String[] permissions);

    boolean resourceUserGroupPermissionUpdate(String target, String type, List<ResourceUserGroupPermissionUpdateVO> list);

    IPage<ResourceUserGroupPermissionVO> resourceUserGroupPermissionPage(String resourceId, String type, int current, int size, String name, String[] permissions);

    List<UserGroupResourceAuthVO> resourceUserGroup(String resourceType, String resourceId);
    boolean resourceUserGroup(String resourceType, String resourceId,List<UserGroupResourceAuthDTO> list);

    IPage<ResourceUserGroupUserAuthVO> resourceUserGroupMembers(String resourceType, String resourceId, String groupId, int current, int size, String username, String nickname);

    boolean resourceUserGroupMembers(String resourceType, String resourceId, String groupId, List<UserResourceAuthDTO> list);

    List<ResourcePermissionVO> getByUserId(String userId);
}
