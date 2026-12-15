package com.maxkb4j.system.controller;


import cn.dev33.satoken.annotation.SaCheckRole;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.system.entity.PortalEntity;
import com.maxkb4j.system.service.IPortalService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class PortalController {
    private final IPortalService portalService;

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/portal")
    public R<PortalEntity> portal() {
        return R.data(portalService.getPortalInfo());
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping(value = "/portal", consumes = MediaType.APPLICATION_JSON_VALUE)
    public R<PortalEntity> portal(@RequestBody PortalEntity info) {
        return R.data(portalService.savePortalInfo(info));
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping(value = "/portal", consumes = {
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            MediaType.MULTIPART_FORM_DATA_VALUE
    })
    public R<PortalEntity> portal(@RequestParam String name) {
        return R.data(portalService.updateName(name));
    }

}
