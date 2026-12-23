package com.maxkb4j.application.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.application.entity.ApplicationApiKeyEntity;
import com.maxkb4j.application.dto.ApiKeyUpdateDTO;
import com.maxkb4j.application.vo.ApplicationApiKeyVO;
import com.maxkb4j.application.service.IApplicationApiKeyService;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.common.enums.PermissionEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class ApplicationKeyController {

    private final IApplicationApiKeyService apiKeyService;

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_API_KEY)
    @GetMapping("/application/{id}/application_key/{current}/{size}")
    public R<IPage<ApplicationApiKeyVO>> listApikey(@PathVariable("id") String id,
                                                    @PathVariable("current") int current,
                                                    @PathVariable("size") int size) {
        return R.data(BeanUtil.copyPage(apiKeyService.listApikey(id, current, size), ApplicationApiKeyVO.class));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_API_KEY)
    @PostMapping("/application/{id}/application_key")
    public R<ApplicationApiKeyEntity> createApikey(@PathVariable("id") String id) {
        return R.data(apiKeyService.createApikey(id));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_API_KEY)
    @PutMapping("/application/{id}/application_key/{apiKeyId}")
    public R<Boolean> updateApikey(@PathVariable("id") String id, @PathVariable("apiKeyId") String apiKeyId, @RequestBody ApiKeyUpdateDTO dto) {
        ApplicationApiKeyEntity apiKeyEntity = new ApplicationApiKeyEntity();
        apiKeyEntity.setIsActive(dto.getIsActive());
        apiKeyEntity.setAllowCrossDomain(dto.getAllowCrossDomain());
        apiKeyEntity.setCrossDomainList(dto.getCrossDomainList());
        apiKeyEntity.setIsPermanent(dto.getIsPermanent());
        apiKeyEntity.setExpireTime(dto.getExpireTime());
        apiKeyEntity.setRemark(dto.getRemark());
        return R.status(apiKeyService.updateApikey(id, apiKeyId, apiKeyEntity));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_API_KEY)
    @DeleteMapping("/application/{id}/application_key/{apiKeyId}")
    public R<Boolean> deleteApikey(@PathVariable("id") String id, @PathVariable("apiKeyId") String apiKeyId) {
        return R.status(apiKeyService.deleteApikey(id, apiKeyId));
    }

}
