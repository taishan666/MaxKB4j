package com.maxkb4j.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.application.dto.ApplicationApiKeyDTO;
import com.maxkb4j.application.entity.ApplicationApiKeyEntity;
import com.maxkb4j.application.mapper.ApplicationApiKeyMapper;
import com.maxkb4j.application.service.IApplicationApiKeyService;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.util.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author tarzan
 * @date 2025-01-02 09:01:12
 */
@Service
@RequiredArgsConstructor
public class ApplicationApiKeyServiceImpl extends ServiceImpl<ApplicationApiKeyMapper, ApplicationApiKeyEntity> implements IApplicationApiKeyService {

    private final UserContext userContext;

    public IPage<ApplicationApiKeyEntity> listApikey(String appId, int current, int size) {
        return this.lambdaQuery()
                .eq(ApplicationApiKeyEntity::getApplicationId, appId)
                .orderByDesc(ApplicationApiKeyEntity::getCreateTime)
                .page(new Page<>(current, size));
    }

    public ApplicationApiKeyEntity createApikey(String appId) {
        ApplicationApiKeyEntity entity = new ApplicationApiKeyEntity();
        entity.setApplicationId(appId);
        entity.setIsActive(true);
        entity.setAllowCrossDomain(false);
        entity.setSecretKey(AppConst.APP_KEY_PREFIX + IdWorker.get32UUID());
        entity.setUserId(userContext.getUserId());
        entity.setCrossDomainList(List.of());
        entity.setIsPermanent(true);
        this.save(entity);
        return entity;
    }

    public Boolean updateApikey(String appId, String apiKeyId, ApplicationApiKeyEntity apiKeyEntity) {
        apiKeyEntity.setApplicationId(null);
        return baseMapper.update(apiKeyEntity,
                Wrappers.<ApplicationApiKeyEntity>lambdaUpdate()
                        .eq(ApplicationApiKeyEntity::getId, apiKeyId)
                        .eq(ApplicationApiKeyEntity::getApplicationId, appId)) > 0;
    }

    public Boolean deleteApikey(String appId, String apiKeyId) {
        return baseMapper.delete(
                Wrappers.<ApplicationApiKeyEntity>lambdaQuery()
                        .eq(ApplicationApiKeyEntity::getId, apiKeyId)
                        .eq(ApplicationApiKeyEntity::getApplicationId, appId)) > 0;
    }

    public ApplicationApiKeyDTO getBySecretKey(String secretKey) {
        ApplicationApiKeyEntity entity = this.lambdaQuery().eq(ApplicationApiKeyEntity::getSecretKey, secretKey).last("limit 1").one();
        return BeanUtil.copy(entity, ApplicationApiKeyDTO.class);
    }
}
