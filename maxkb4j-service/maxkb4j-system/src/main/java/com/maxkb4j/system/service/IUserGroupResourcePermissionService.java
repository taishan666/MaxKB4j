package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.core.support.vo.UserResourcePermissionVO;
import com.maxkb4j.system.entity.UserGroupResourcePermissionEntity;
import com.maxkb4j.system.vo.UserPermissionUpdateVO;

import java.util.List;

public interface IUserGroupResourcePermissionService extends IService<UserGroupResourcePermissionEntity> {

    List<UserResourcePermissionVO> userGroupResourcePermissionList(String groupId, String type, String name, String[] permissions);

    Boolean userGroupPermissionUpdate(String groupId, String type, List<UserPermissionUpdateVO> list);
}
