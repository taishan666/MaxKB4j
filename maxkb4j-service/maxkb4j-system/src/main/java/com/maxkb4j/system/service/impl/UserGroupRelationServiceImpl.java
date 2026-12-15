package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.mapper.UserGroupRelationMapper;
import com.maxkb4j.system.entity.UserGroupRelationEntity;
import com.maxkb4j.system.service.IUserGroupRelationService;
import org.springframework.stereotype.Service;

@Service
public class UserGroupRelationServiceImpl extends ServiceImpl<UserGroupRelationMapper, UserGroupRelationEntity> implements IUserGroupRelationService {
}
