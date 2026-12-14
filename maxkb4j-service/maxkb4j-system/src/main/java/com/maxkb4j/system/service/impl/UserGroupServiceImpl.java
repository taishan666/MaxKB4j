package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.SystemUserGroupEntity;
import com.maxkb4j.system.mapper.SystemUserGroupMapper;
import com.maxkb4j.system.service.IUserGroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@Service
@RequiredArgsConstructor
public class UserGroupServiceImpl extends ServiceImpl<SystemUserGroupMapper, SystemUserGroupEntity> implements IUserGroupService {
}
