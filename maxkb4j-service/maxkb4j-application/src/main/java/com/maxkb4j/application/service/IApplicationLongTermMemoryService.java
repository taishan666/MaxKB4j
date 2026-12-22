package com.maxkb4j.application.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.application.entity.ApplicationLongTermMemoryEntity;

public interface IApplicationLongTermMemoryService extends IService<ApplicationLongTermMemoryEntity> {

    String getMemory(String applicationId, String chatUserId);
}
