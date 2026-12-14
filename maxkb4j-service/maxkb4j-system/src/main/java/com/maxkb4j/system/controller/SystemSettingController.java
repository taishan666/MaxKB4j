package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaIgnore;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.cache.SystemSettingStore;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.common.enums.SettingType;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.system.service.ISystemSettingInternalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class SystemSettingController {

    private final ISystemSettingInternalService systemSettingService;
    private final SystemSettingStore systemSettingStore;

    @SaIgnore
    @GetMapping("/profile")
    public R<JSONObject> getProfile() {
        JSONObject json = new JSONObject();
        json.put("edition", "CE");
        json.put("version", "v2.10.0 (build at 2026-06-23T15:28)");
        json.put("license_is_valid", false);
        json.put("rsa", systemSettingStore.getPublicKey());
        return R.data(json);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @GetMapping("/email_setting")
    public R<JSONObject> getEmailSetting() {
        JSONObject meta = systemSettingService.getSettingMeta(SettingType.Email);
        JSONObject json = meta == null ? new JSONObject() : meta;
        return R.data(json);
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PostMapping("/email_setting")
    public R<Boolean> testEmail(@RequestBody JSONObject meta) {
        if (systemSettingService.testConnect(meta)) {
            return R.status(true);
        } else {
            return R.fail(I18nUtil.get("email.test.connect.failed"));
        }
    }

    @SaCheckRole(type = LoginType.ADMIN, value = RoleConst.ADMIN)
    @PutMapping("/email_setting")
    public R<Boolean> saveEmailSetting(@RequestBody JSONObject meta) {
        return R.status(systemSettingService.saveOrUpdate(meta, SettingType.Email));
    }

}
