package com.maxkb4j.application.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.entity.ApplicationLongTermMemoryEntity;
import com.maxkb4j.application.mapper.ApplicationLongTermMemoryMapper;
import com.maxkb4j.application.service.IApplicationLongTermMemoryService;
import org.springframework.stereotype.Service;

@Service
public class ApplicationLongTermMemoryServiceImpl extends ServiceImpl<ApplicationLongTermMemoryMapper, ApplicationLongTermMemoryEntity> implements IApplicationLongTermMemoryService {

    @Override
    public String getMemory(String applicationId, String chatUserId) {
        ApplicationLongTermMemoryEntity longTermMemory = getLongTermMemory(applicationId, chatUserId);
        return longTermMemory == null ? "" : longTermMemory.getMemory();
    }

    private ApplicationLongTermMemoryEntity getLongTermMemory(String applicationId, String chatUserId) {
        return this.lambdaQuery()
                .select(ApplicationLongTermMemoryEntity::getId, ApplicationLongTermMemoryEntity::getMemory)
                .eq(ApplicationLongTermMemoryEntity::getApplicationId, applicationId)
                .eq(ApplicationLongTermMemoryEntity::getChatUserId, chatUserId)
                .orderByDesc(ApplicationLongTermMemoryEntity::getCreateTime)
                .last("LIMIT 1").one();
    }
}
