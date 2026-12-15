package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.system.dto.SystemUserGroup;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.vo.UserSimpleVO;
import com.maxkb4j.user.dto.UserQuery;

import java.util.List;

public interface ISystemUserGroupService extends IService<SystemUserGroupEntity> {
    IPage<UserSimpleVO> userList(String groupId, int current, int size, UserQuery query);
    boolean removeMember(String groupId, List<String> groupRelationIds);

    List<SystemUserGroup> grouplist();
}
