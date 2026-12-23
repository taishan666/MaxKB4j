package com.maxkb4j.system.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.cache.SystemSettingStore;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.props.SystemProperties;
import com.maxkb4j.common.util.RSAUtil;
import com.maxkb4j.system.constant.UserLanguage;
import com.maxkb4j.system.constant.UserSource;
import com.maxkb4j.system.dto.ChatUserAuthDTO;
import com.maxkb4j.system.dto.ChatUserRePasswordDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.mapper.ChatUserMapper;
import com.maxkb4j.system.security.PasswordService;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Objects;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Service
@RequiredArgsConstructor
public class ChatUserServiceImpl extends ServiceImpl<ChatUserMapper, ChatUserEntity> implements IChatUserService {

    /**
     * 口令允许的特殊字符，与 MaxKB 的 PASSWORD_REGEX 保持一致
     */
    private static final String PASSWORD_SPECIAL_CHARS = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";

    private final PasswordService passwordService;

    private final SystemProperties systemProperties;

    private final SystemSettingStore systemSettingStore;

    @Override
    public IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, UserQuery query) {
        return baseMapper.pageList(userPage,query);
    }

    @Override
    public IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query) {
        return baseMapper.groupPageList(userPage,groupId,query);
    }

    @Override
    public JSONObject resolveChatUser(ChatUserType chatUserType, String chatUserId, Map<String, Object> formData) {
        if (ChatUserType.CHAT_USER.equals(chatUserType)){
            ChatUserEntity chatUser = super.lambdaQuery().select(ChatUserEntity::getUsername,ChatUserEntity::getNickname).eq(ChatUserEntity::getId, chatUserId).one();
            return new JSONObject(Map.of("id", chatUserId,"username", chatUser.getUsername(),"nickname", chatUser.getNickname()));
        }
        if (formData!=null&&formData.containsKey("asker")){
            Object asker = formData.get("asker");
            if (asker instanceof String){
                return new JSONObject(Map.of("id", chatUserId,"username", asker));
            }else if (asker instanceof JSONObject){
                return (JSONObject)asker;
            }
        }
        return new JSONObject(Map.of("id", chatUserId,"username", "游客"));
    }

    @Override
    public ChatUserAuthDTO authenticate(String username, String password) {
        if (StringUtils.isBlank(username) || StringUtils.isBlank(password)) {
            return null;
        }
        ChatUserEntity chatUser = super.lambdaQuery()
                .select(ChatUserEntity::getId, ChatUserEntity::getUsername, ChatUserEntity::getNickname,
                        ChatUserEntity::getPassword, ChatUserEntity::getIsActive)
                .eq(ChatUserEntity::getUsername, username)
                .eq(ChatUserEntity::getSource, UserSource.LOCAL)
                .one();
        if (chatUser == null || !verifyPassword(password, chatUser.getPassword())) {
            return null;
        }
        // 存量非 BCrypt 口令（MD5 / 明文）验证通过后升级为 BCrypt
        if (passwordService.isLegacyHash(chatUser.getPassword())) {
            ChatUserEntity upgrade = new ChatUserEntity();
            upgrade.setId(chatUser.getId());
            upgrade.setPassword(passwordService.encode(password));
            super.updateById(upgrade);
        }
        ChatUserAuthDTO dto = new ChatUserAuthDTO();
        dto.setId(chatUser.getId());
        dto.setUsername(chatUser.getUsername());
        dto.setNickname(chatUser.getNickname());
        dto.setIsActive(chatUser.getIsActive());
        dto.setSource(chatUser.getSource());
        return dto;
    }

    @Override
    public ChatUserAuthDTO getChatUserById(String userId) {
        if (StringUtils.isBlank(userId)) {
            return null;
        }
        ChatUserEntity chatUser = super.lambdaQuery()
                .select(ChatUserEntity::getId, ChatUserEntity::getUsername, ChatUserEntity::getNickname,
                        ChatUserEntity::getIsActive, ChatUserEntity::getSource)
                .eq(ChatUserEntity::getId, userId)
                .one();
        if (chatUser == null) {
            return null;
        }
        ChatUserAuthDTO dto = new ChatUserAuthDTO();
        dto.setId(chatUser.getId());
        dto.setUsername(chatUser.getUsername());
        dto.setNickname(chatUser.getNickname());
        dto.setIsActive(chatUser.getIsActive());
        dto.setSource(chatUser.getSource());
        return dto;
    }

    @Override
    public JSONObject chatUserProfile(String chatUserId, String source) {
        if (StringUtils.isBlank(chatUserId)) {
            return null;
        }
        ChatUserEntity chatUser = super.lambdaQuery()
                .select(ChatUserEntity::getId, ChatUserEntity::getUsername, ChatUserEntity::getNickname,
                        ChatUserEntity::getEmail, ChatUserEntity::getPassword, ChatUserEntity::getSource,
                        ChatUserEntity::getLanguage)
                .eq(ChatUserEntity::getId, chatUserId)
                .one();
        if (chatUser == null) {
            return null;
        }
        // 令牌中的登录来源优先，缺省时回退到用户自身的来源
        String loginSource = StringUtils.isNotBlank(source) ? source : chatUser.getSource();
        JSONObject profile = new JSONObject();
        profile.put("id", chatUser.getId());
        profile.put("username", chatUser.getUsername());
        profile.put("nick_name", chatUser.getNickname());
        profile.put("email", chatUser.getEmail());
        profile.put("language", chatUser.getLanguage());
        profile.put("source", loginSource);
        // 未实现对话用户 token 配额与 License 校验，与未授权场景保持一致返回 null
        profile.put("token_quota", null);
        profile.put("is_edit_password", UserSource.LOCAL.equalsIgnoreCase(loginSource)
                && isDefaultPassword(chatUser.getPassword()));
        return profile;
    }

    /**
     * 判断口令是否仍为系统默认口令，用于提示用户修改口令。
     */
    private boolean isDefaultPassword(String storedPassword) {
        String defaultPassword = systemProperties.getDefaultPassword();
        return StringUtils.isNotBlank(defaultPassword) && verifyPassword(defaultPassword, storedPassword);
    }

    /**
     * 校验口令：兼容 BCrypt、存量 MD5 以及管理端直接写入的明文口令。
     */
    private boolean verifyPassword(String rawPassword, String storedPassword) {
        if (passwordService.matches(rawPassword, storedPassword)) {
            return true;
        }
        // 管理端新增/重置对话用户口令时按明文落库，此处常量时间比对以兼容存量数据
        return storedPassword != null
                && MessageDigest.isEqual(storedPassword.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public boolean rePassword(String userId, ChatUserRePasswordDTO dto) {
        ChatUserEntity chatUser = super.lambdaQuery()
                .select(ChatUserEntity::getId, ChatUserEntity::getSource)
                .eq(ChatUserEntity::getId, userId)
                .one();
        if (chatUser == null) {
            throw new ApiException("chat.user.not.exists");
        }
        String password = dto.getPassword();
        String rePassword = dto.getRePassword();
        // 加密传输时以解密结果为准
        if (StringUtils.isNotBlank(dto.getEncryptedData())) {
            JSONObject decrypted = decryptPasswordData(dto.getEncryptedData());
            if (decrypted.containsKey("password")) {
                password = decrypted.getString("password");
            }
            if (decrypted.containsKey("rePassword")) {
                rePassword = decrypted.getString("rePassword");
            } else if (decrypted.containsKey("re_password")) {
                rePassword = decrypted.getString("re_password");
            }
        }
        validatePassword(password, rePassword);
        // 第三方来源用户无本地口令，不允许修改
        if (!UserSource.LOCAL.equalsIgnoreCase(chatUser.getSource())) {
            throw new ApiException("chat.user.third.party.password");
        }
        ChatUserEntity update = new ChatUserEntity();
        update.setId(userId);
        update.setPassword(passwordService.encode(password));
        return super.updateById(update);
    }

    @Override
    public boolean switchLanguage(String chatUserId, String language) {
        if (StringUtils.isBlank(chatUserId)) {
            throw new ApiException("chat.user.not.exists");
        }
        String supported = UserLanguage.SUPPORTED.stream()
                .filter(item -> item.equalsIgnoreCase(language))
                .findFirst()
                .orElse(null);
        if (supported == null) {
            throw new ApiException("chat.user.language.not.supported", String.join(",", UserLanguage.SUPPORTED));
        }
        ChatUserEntity update = new ChatUserEntity();
        update.setId(chatUserId);
        update.setLanguage(supported);
        super.updateById(update);
        return true;
    }

    @Override
    public boolean resetCurrentUserPassword(String chatUserId, String source, String password, String rePassword) {
        ChatUserEntity chatUser = super.lambdaQuery()
                .select(ChatUserEntity::getId, ChatUserEntity::getSource)
                .eq(ChatUserEntity::getId, chatUserId)
                .one();
        // 用户不存在、用户自身来源或令牌来源非本地时，均不允许修改口令
        if (chatUser == null || !UserSource.LOCAL.equalsIgnoreCase(chatUser.getSource())
                || (StringUtils.isNotBlank(source) && !UserSource.LOCAL.equalsIgnoreCase(source))) {
            throw new ApiException("chat.user.third.party.password");
        }
        validatePassword(password, rePassword);
        ChatUserEntity update = new ChatUserEntity();
        update.setId(chatUserId);
        update.setPassword(passwordService.encode(password));
        return super.updateById(update);
    }

    /**
     * 校验新口令：非空、复杂度与两次输入一致。
     */
    private void validatePassword(String password, String rePassword) {
        if (StringUtils.isBlank(password) || StringUtils.isBlank(rePassword)) {
            throw new ApiException("user.password.empty");
        }
        if (!isValidPassword(password) || !isValidPassword(rePassword)) {
            throw new ApiException("user.password.invalid");
        }
        if (!Objects.equals(password, rePassword)) {
            throw new ApiException("user.password.not.match");
        }
    }

    /**
     * 解密前端 RSA 加密的口令数据，解密结果非 JSON 对象时忽略（保持原请求参数）。
     */
    private JSONObject decryptPasswordData(String encryptedData) {
        try {
            String text = RSAUtil.rsaLongDecrypt(encryptedData, systemSettingStore.getPrivateKey());
            Object parsed = text == null ? null : JSON.parse(text);
            return parsed instanceof JSONObject ? (JSONObject) parsed : new JSONObject();
        } catch (Exception e) {
            throw new ApiException("user.password.decrypt.error");
        }
    }

    /**
     * 口令复杂度校验：6-20 位，且同时包含小写字母、大写字母、数字与特殊字符。
     */
    private boolean isValidPassword(String password) {
        if (password.length() < 6 || password.length() > 20) {
            return false;
        }
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean special = false;
        for (char c : password.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else if (PASSWORD_SPECIAL_CHARS.indexOf(c) >= 0) {
                special = true;
            } else {
                // 出现允许字符集之外的字符
                return false;
            }
        }
        return lower && upper && digit && special;
    }
}
