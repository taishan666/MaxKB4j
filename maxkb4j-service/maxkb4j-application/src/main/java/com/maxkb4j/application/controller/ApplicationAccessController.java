package com.maxkb4j.application.controller;

import com.maxkb4j.application.dto.ApplicationAccessTokenDTO;
import com.maxkb4j.application.entity.ApplicationAccessTokenEntity;
import com.maxkb4j.application.service.IApplicationAccessTokenInternalService;
import com.maxkb4j.application.vo.ApplicationAccessTokenVO;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.util.BeanUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * @author tarzan
 * @date 2024-12-25 13:09:54
 */
@RestController
@RequestMapping(AppConst.ADMIN_WORKSPACE_API)
@RequiredArgsConstructor
public class ApplicationAccessController {

    private final IApplicationAccessTokenInternalService accessTokenService;

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_ACCESS)
    @GetMapping("/application/{id}/access_token")
    public R<ApplicationAccessTokenVO> getAccessToken(@PathVariable("id") String id) {
        ApplicationAccessTokenEntity e = accessTokenService.accessToken(id);
        return R.data(e == null ? null : BeanUtil.copy(e, ApplicationAccessTokenVO.class));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_ACCESS)
    @PutMapping("/application/{id}/access_token")
    public R<ApplicationAccessTokenVO> updateAccessToken(@PathVariable("id") String id, @Valid @RequestBody ApplicationAccessTokenDTO dto) {
        ApplicationAccessTokenEntity e = accessTokenService.updateAccessToken(id, dto);
        return R.data(e == null ? null : BeanUtil.copy(e, ApplicationAccessTokenVO.class));
    }

    @SaCheckPerm(PermissionEnum.APPLICATION_OVERVIEW_ACCESS)
    @PutMapping("/application/{id}/enable_api_key")
    public R<ApplicationAccessTokenVO> enableApiKey(@PathVariable("id") String id, @Valid @RequestBody ApplicationAccessTokenDTO dto) {
        ApplicationAccessTokenEntity e = accessTokenService.updateAccessToken(id, dto);
        return R.data(e == null ? null : BeanUtil.copy(e, ApplicationAccessTokenVO.class));
    }

}
