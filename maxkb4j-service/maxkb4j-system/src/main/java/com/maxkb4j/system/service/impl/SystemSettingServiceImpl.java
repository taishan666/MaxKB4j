package com.maxkb4j.system.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.util.BeanUtil;
import com.maxkb4j.system.dto.SystemSetting;
import com.maxkb4j.system.entity.SystemSettingEntity;
import com.maxkb4j.common.enums.SettingType;
import com.maxkb4j.system.mapper.SystemSettingMapper;
import com.maxkb4j.system.service.EmailService;
import com.maxkb4j.system.service.ISystemSettingInternalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@Service
@RequiredArgsConstructor
public class SystemSettingServiceImpl extends ServiceImpl<SystemSettingMapper, SystemSettingEntity> implements ISystemSettingInternalService {

    private final EmailService emailService;

    public boolean testConnect(JSONObject meta) {
        return emailService.testConnect(meta);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean saveOrUpdate(JSONObject meta, SettingType settingType) {
        SystemSettingEntity systemSetting = new SystemSettingEntity();
        systemSetting.setMeta(meta);
        systemSetting.setType(settingType.getType());
        return this.saveOrUpdate(systemSetting);
    }

    @Override
    public JSONObject getSettingMeta(SettingType settingType) {
        SystemSettingEntity systemSetting = this.lambdaQuery()
                .eq(SystemSettingEntity::getType, settingType.getType()).one();
        return systemSetting == null ? null : systemSetting.getMeta();
    }

    @Override
    public List<SystemSetting> listAll() {
        return BeanUtil.copyList(super.list(), SystemSetting.class);
    }
}
