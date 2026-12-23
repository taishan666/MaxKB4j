package com.maxkb4j.system.service;

import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.system.dto.ChatUserAuthDTO;
import com.maxkb4j.system.vo.ChatUserProfileVO;

import java.util.Map;

public interface IChatUserApi {

    JSONObject resolveChatUser(ChatUserType chatUserType, String chatUserId, Map<String, Object> formData);

    /**
     * 校验对话用户的本地口令。
     * <p>仅匹配来源为 LOCAL 的对话用户；用户不存在、来源不符或口令错误时返回 {@code null}，
     * 由调用方统一按「用户名或密码错误」处理，避免用户名枚举。</p>
     *
     * @param username 用户名
     * @param password 明文口令
     * @return 认证通过的对话用户信息，未通过返回 {@code null}
     */
    ChatUserAuthDTO authenticate(String username, String password);

    /**
     * 按 ID 获取对话用户认证信息（含启用状态与来源，不含口令）。
     *
     * @param userId 对话用户ID
     * @return 用户信息，不存在时返回 {@code null}
     */
    ChatUserAuthDTO getChatUserById(String userId);

    /**
     * 获取对话用户详情（不含口令）。
     * <p>对应 MaxKB 的 {@code ChatUserProfileSerializer.profile()}。</p>
     *
     * @param chatUserId 对话用户ID
     * @param source     令牌中的登录来源，为空时取用户自身的来源
     * @return 用户详情，用户不存在时返回 {@code null}
     */
    ChatUserProfileVO chatUserProfile(String chatUserId, String source);

    /**
     * 切换对话用户语言。
     * <p>对应 MaxKB 的 {@code ChatUserLanguageSerializer.switch()}。</p>
     *
     * @param chatUserId 对话用户ID
     * @param language   目标语言，不在系统支持的语言列表内时抛出异常
     * @return 是否成功
     */
    boolean switchLanguage(String chatUserId, String language);

    /**
     * 修改对话用户自身口令，仅本地（LOCAL）来源用户允许修改。
     * <p>对应 MaxKB 的 {@code RePasswordSerializer.reset_password()}。</p>
     *
     * @param chatUserId 对话用户ID
     * @param source     令牌中的登录来源，为空时仅校验用户自身的来源
     * @param password   新口令
     * @param rePassword 确认口令
     * @return 是否成功
     */
    boolean resetCurrentUserPassword(String chatUserId, String source, String password, String rePassword);
}
