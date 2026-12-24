package com.maxkb4j.system.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.enums.ChatUserType;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.props.SystemProperties;
import com.maxkb4j.common.security.RsaPayload;
import com.maxkb4j.system.constant.UserLanguage;
import com.maxkb4j.system.constant.UserSource;
import com.maxkb4j.system.dto.ChatUserAuthDTO;
import com.maxkb4j.system.dto.ChatUserDTO;
import com.maxkb4j.system.dto.ChatUserRePasswordDTO;
import com.maxkb4j.system.dto.UserAddGroupDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.entity.UserGroupRelationEntity;
import com.maxkb4j.system.mapper.ChatUserMapper;
import com.maxkb4j.system.security.PasswordHelper;
import com.maxkb4j.system.security.PasswordPolicy;
import com.maxkb4j.system.service.IChatUserService;
import com.maxkb4j.system.service.IUserGroupRelationService;
import com.maxkb4j.system.vo.ChatUserProfileVO;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Service
@RequiredArgsConstructor
public class ChatUserServiceImpl extends ServiceImpl<ChatUserMapper, ChatUserEntity> implements IChatUserService {

    private final PasswordHelper passwordHelper;
    private final PasswordPolicy passwordPolicy;
    private final RsaPayload rsaPayload;
    private final SystemProperties systemProperties;
    private final IUserGroupRelationService userGroupRelationService;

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
        if (chatUser == null || !passwordHelper.verifyPassword(password, chatUser.getPassword())) {
            return null;
        }
        // 存量非 BCrypt 口令（MD5 / 明文）验证通过后升级为 BCrypt
        if (passwordHelper.isLegacyHash(chatUser.getPassword())) {
            ChatUserEntity upgrade = new ChatUserEntity();
            upgrade.setId(chatUser.getId());
            upgrade.setPassword(passwordHelper.encode(password));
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
    public ChatUserProfileVO chatUserProfile(String chatUserId, String source) {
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
        ChatUserProfileVO profile = new ChatUserProfileVO();
        profile.setId(chatUser.getId());
        profile.setUsername(chatUser.getUsername());
        profile.setNickname(chatUser.getNickname());
        profile.setEmail(chatUser.getEmail());
        profile.setLanguage(chatUser.getLanguage());
        profile.setSource(loginSource);
        profile.setIsEditPassword(UserSource.LOCAL.equalsIgnoreCase(loginSource)
                && StringUtils.isNotBlank(systemProperties.getDefaultPassword())
                && passwordHelper.verifyPassword(systemProperties.getDefaultPassword(), chatUser.getPassword()));
        profile.setTokenQuota(null);
        return profile;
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
            JSONObject decrypted = rsaPayload.decryptJson(dto.getEncryptedData());
            if (decrypted.containsKey("password")) {
                password = decrypted.getString("password");
            }
            if (decrypted.containsKey("rePassword")) {
                rePassword = decrypted.getString("rePassword");
            } else if (decrypted.containsKey("re_password")) {
                rePassword = decrypted.getString("re_password");
            }
        }
        passwordPolicy.validate(password, rePassword);
        // 第三方来源用户无本地口令，不允许修改
        if (!UserSource.LOCAL.equalsIgnoreCase(chatUser.getSource())) {
            throw new ApiException("chat.user.third.party.password");
        }
        ChatUserEntity update = new ChatUserEntity();
        update.setId(userId);
        update.setPassword(passwordHelper.encode(password));
        return super.updateById(update);
    }

    @Transactional
    @Override
    public boolean saveUser(ChatUserDTO dto) {
        dto.setSource(UserSource.LOCAL);
        dto.setIsActive(true);
        dto.setPassword(rsaPayload.decryptText(dto.getPassword()));
        //todo
        super.save(dto);
        List<String> userGroupIds = dto.getUserGroupIds();
        return userGroupRelationService.saveBatch(userGroupIds.stream().map(groupId -> UserGroupRelationEntity.builder().userId(dto.getId()).groupId(groupId).build()).toList());

    }

    @Transactional
    @Override
    public boolean updateUser(ChatUserDTO dto) {
        String id = dto.getId();
        if (Objects.nonNull(dto.getUserGroupIds())) {
            userGroupRelationService.lambdaUpdate().eq(UserGroupRelationEntity::getUserId, id).remove();
            List<String> userGroupIds = dto.getUserGroupIds();
            return userGroupRelationService.saveBatch(userGroupIds.stream().map(groupId -> UserGroupRelationEntity.builder().userId(id).groupId(groupId).build()).toList());
        }
        return super.updateById(dto);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean delete(String id) {
        super.removeById(id);
        return userGroupRelationService.lambdaUpdate().eq(UserGroupRelationEntity::getUserId, id).remove();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean batchDelete(List<String> ids) {
        if (ids.isEmpty()) {
            return true;
        }
        super.removeByIds(ids);
        return userGroupRelationService.lambdaUpdate().in(UserGroupRelationEntity::getUserId, ids).remove();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean batchAddGroup(UserAddGroupDTO dto) {
        List<String> userIds = dto.getIds();
        List<String> userGroupIds = dto.getUserGroupIds();
        if (userIds.isEmpty() || userGroupIds.isEmpty()) {
            return true;
        }
        List<UserGroupRelationEntity> relations = new ArrayList<>();
        if (Boolean.FALSE.equals(dto.getIsAppend())) {
            userGroupRelationService.lambdaUpdate().in(UserGroupRelationEntity::getUserId, userIds).remove();
            for (String groupId : userGroupIds) {
                for (String userId : userIds) {
                    relations.add(UserGroupRelationEntity.builder().userId(userId).groupId(groupId).build());
                }
            }
        } else {
            List<UserGroupRelationEntity> existRelations = userGroupRelationService.lambdaQuery()
                    .in(UserGroupRelationEntity::getGroupId, userGroupIds)
                    .in(UserGroupRelationEntity::getUserId, userIds)
                    .list();
            // 将已存在的 (groupId, userId) 组合存入 Set，O(1) 查找
            Set<String> existKeys = existRelations.stream()
                    .map(r -> r.getGroupId() + "_" + r.getUserId())
                    .collect(Collectors.toSet());
            for (String groupId : userGroupIds) {
                for (String userId : userIds) {
                    if (!existKeys.contains(groupId + "_" + userId)) {
                        relations.add(UserGroupRelationEntity.builder().userId(userId).groupId(groupId).build());
                    }
                }
            }
        }
        if (!relations.isEmpty()) {
            return userGroupRelationService.saveBatch(relations);
        }
        return true;
    }

    @Override
    public List<ChatUserEntity> userList(UserQuery dto) {
        LambdaQueryWrapper<ChatUserEntity> wrapper = Wrappers.lambdaQuery();
        if (dto.getUsername() != null && !dto.getUsername().isEmpty()) {
            wrapper.like(ChatUserEntity::getUsername, dto.getUsername());
        }
        if (dto.getNickname() != null && !dto.getNickname().isEmpty()) {
            wrapper.like(ChatUserEntity::getNickname, dto.getNickname());
        }
        if (dto.getSource() != null && !dto.getSource().isEmpty()) {
            wrapper.eq(ChatUserEntity::getSource, dto.getSource());
        }
        return super.list(wrapper);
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
        passwordPolicy.validate(password, rePassword);
        ChatUserEntity update = new ChatUserEntity();
        update.setId(chatUserId);
        update.setPassword(passwordHelper.encode(password));
        return super.updateById(update);
    }

}
