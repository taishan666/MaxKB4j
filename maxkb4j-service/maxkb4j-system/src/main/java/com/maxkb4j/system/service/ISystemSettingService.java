package com.maxkb4j.system.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.common.enums.SettingType;
import com.maxkb4j.system.dto.SystemSetting;
import com.maxkb4j.system.entity.SystemSettingEntity;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface ISystemSettingService extends IService<SystemSettingEntity> {
    @Transactional(rollbackFor = Exception.class)
    boolean saveOrUpdate(JSONObject meta, SettingType settingType);

    JSONObject getSettingMeta(SettingType settingType);

    boolean testConnect(JSONObject meta);

    List<SystemSetting> listAll();
}
