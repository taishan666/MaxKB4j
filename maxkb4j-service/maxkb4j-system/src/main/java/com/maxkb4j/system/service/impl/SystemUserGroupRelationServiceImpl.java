package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.SystemUserGroupRelationEntity;
import com.maxkb4j.system.mapper.SystemUserGroupRelationMapper;
import com.maxkb4j.system.service.ISystemUserGroupRelationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@Service
@RequiredArgsConstructor
public class SystemUserGroupRelationServiceImpl extends ServiceImpl<SystemUserGroupRelationMapper, SystemUserGroupRelationEntity> implements ISystemUserGroupRelationService {
}
