package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.system.entity.PortalEntity;

public interface IPortalService extends IPortalApi,IService<PortalEntity> {

    PortalEntity getPortalInfo();

    PortalEntity savePortalInfo(PortalEntity info);

    PortalEntity updateName(String name);
}
