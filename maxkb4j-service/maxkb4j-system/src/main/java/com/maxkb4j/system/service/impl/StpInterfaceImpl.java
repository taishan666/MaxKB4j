package com.maxkb4j.system.service.impl;

import cn.dev33.satoken.stp.StpInterface;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.maxkb4j.common.auth.constants.PermissionConstants;
import com.maxkb4j.common.constant.Operate;
import com.maxkb4j.common.constant.Permission;
import com.maxkb4j.common.constant.ResourceGroup;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.entity.UserResourcePermissionEntity;
import com.maxkb4j.system.mapper.UserMapper;
import com.maxkb4j.system.service.IUserGroupResourcePermissionService;
import com.maxkb4j.system.service.IUserResourcePermissionService;
import com.maxkb4j.system.vo.ResourcePermissionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 自定义权限加载接口实现类
 */
@RequiredArgsConstructor
@Component    // 保证此类被 SpringBoot 扫描，完成 Sa-Token 的自定义权限验证扩展
public class StpInterfaceImpl implements StpInterface {

    private final UserMapper userMapper;
    private final IUserResourcePermissionService userResourcePermissionService;
    private final IUserGroupResourcePermissionService userGroupResourcePermissionService;

    /**
     * 返回一个账号所拥有的权限码集合
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        if (getActiveUser(loginId) == null) {
            return List.of();
        }
        Map<String, List<PermissionConstants>> RESOURCE_PERMISSION_MAP = PermissionConstants.RESOURCE_PERMISSION_MAP;
        Set<String> permissions = new LinkedHashSet<>();
        String userId=String.valueOf(loginId);
        List<ResourcePermissionVO> userResourcePerms = userResourcePermissionService.getByUserId(userId);
        List<ResourcePermissionVO> userGroupResourcePerms= userGroupResourcePermissionService.getByUserId(userId);
        for (ResourcePermissionVO userResourcePermission : userResourcePerms) {
            List<String> permissionList = userResourcePermission.getPermissionList();
            if (permissionList == null || permissionList.isEmpty()) {
                continue;
            }
            // all_permissions = flat_map([RESOURCE_PERMISSION_MAP.get(f"{auth_target_type}_{rp}") for rp in permission_list if rp in VIEW/MANAGE])
            List<PermissionConstants> allPermissions = new ArrayList<>();
            for (String resourcePermission : permissionList) {
                if (!Permission.VIEW.equals(resourcePermission) && !Permission.MANAGE.equals(resourcePermission)) {
                    continue;
                }
                List<PermissionConstants> list = RESOURCE_PERMISSION_MAP.get(
                        userResourcePermission.getAuthTargetType() + "_" + resourcePermission);
                if (list != null) {
                    allPermissions.addAll(list);
                }
            }
            // 按资源权限 key 分组，位掩码按位或合并；与 MaxKB 一致，profile 中权限值输出为小写十六进制字符串（无 0x 前缀）
            Map<String, Long> permissionMap = allPermissions.stream()
                    .collect(Collectors.groupingBy(
                            p -> p.getValue().getResourcePermissionKey(userResourcePermission.getWorkspaceId(), userResourcePermission.getTargetId()),
                            Collectors.reducing(0L, p -> p.getValue().bit(), (x, y) -> x | y)));
            permissionMap.forEach((k, v) -> permissions.add(k + ":" + Long.toHexString(v)));
        }
        permissions.add("APPLICATION:w:default:r:default:fffffffffff");
        permissions.add("KNOWLEDGE:w:default:r:default:fffffffffff");
        permissions.add("TOOL:w:default:r:default:fffffffffff");
        return new ArrayList<>(permissions);
    }

    private List<String> baseResourceGroup(){
        return List.of(ResourceGroup.APPLICATION,ResourceGroup.KNOWLEDGE,ResourceGroup.TOOL,ResourceGroup.MODEL);
    }

    private Set<String> getWorkspaceDefaultPermission(){
        return Arrays.stream(PermissionEnum.values())
                .filter(e-> baseResourceGroup().contains(e.getResourceGroup())&&(Operate.CREATE.equals(e.getOperate())||Operate.READ.equals(e.getOperate())))
                .map(PermissionEnum::getResourcePerm).collect(Collectors.toSet());
    }

    private Set<String> getWorkspaceResourcePermission(UserResourcePermissionEntity userResourcePermission){
        List<PermissionEnum> resourcePermissionEnums = PermissionEnum.getPermissions(
                userResourcePermission.getAuthTargetType(), userResourcePermission.getPermissionList());
        String targetId=userResourcePermission.getTargetId();
        return resourcePermissionEnums.stream()
                .map(e -> {
                    if (baseResourceGroup().contains(e.getResourceGroup()) && Operate.CREATE.equals(e.getOperate())) {
                        // CREATE 操作不绑定授权目标，生成全局权限码
                        return e.getResourcePerm();
                    }
                    return e.getResourcePermKey(targetId);
                })
                .collect(Collectors.toSet());
    }

    /**
     * 返回一个账号所拥有的角色标识集合 (权限与角色可分开校验)
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        UserEntity user = getActiveUser(loginId);
        if (user == null || user.getRole() == null) {
            return List.of();
        }
        return List.of(user.getRole());
    }

    private UserEntity getActiveUser(Object loginId) {
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.select(UserEntity::getRole);
        wrapper.eq(UserEntity::getId, loginId);
        wrapper.eq(UserEntity::getIsActive, true);
        wrapper.select(UserEntity::getId, UserEntity::getRole);
        return userMapper.selectOne(wrapper);
    }

}
