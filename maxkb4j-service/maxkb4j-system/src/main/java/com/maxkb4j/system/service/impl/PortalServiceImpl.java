package com.maxkb4j.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.system.entity.PortalEntity;
import com.maxkb4j.system.mapper.PortalMapper;
import com.maxkb4j.system.service.IPortalService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PortalServiceImpl extends ServiceImpl<PortalMapper, PortalEntity> implements IPortalService {

    @Override
    public PortalEntity getPortalInfo() {
        return lambdaQuery().one();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PortalEntity savePortalInfo(PortalEntity entity) {
        PortalEntity existing = lambdaQuery().one();
        entity.setId(existing == null ? null : existing.getId());
        saveOrUpdate(entity);
        return getPortalInfo();
    }

    @Override
    public PortalEntity updateName(String name) {
        PortalEntity existing = lambdaQuery().one();
        if (existing != null) {
            existing.setName(name);
            updateById(existing);
        }
        return existing;
    }

}
