package com.maxkb4j.system.service;

import java.util.Set;

/**
 * 对话用户资源授权「对外」契约：供其它模块判断门户应用对某个对话用户是否可见。
 *
 * @author tarzan
 */
public interface IChatUserAuthorizeApi {

    /**
     * 判断是否为已注册的对话用户（门户登录认证应用仅对已存在的对话用户开放）。
     *
     * @param userId 对话用户ID
     * @return 是否存在
     */
    boolean existsChatUser(String userId);

    /**
     * 查询该对话用户被授权访问的资源ID集合（个人授权 + 所在用户组授权）。
     *
     * @param userId       对话用户ID
     * @param resourceType 资源类型，见 {@link com.maxkb4j.system.constant.AuthTargetType}
     * @return 已授权（is_auth=true）的资源ID集合，无授权时返回空集合
     */
    Set<String> listAuthorizedResourceIds(String userId, String resourceType);
}
