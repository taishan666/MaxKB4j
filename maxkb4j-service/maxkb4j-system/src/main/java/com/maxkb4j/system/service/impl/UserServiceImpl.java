package com.maxkb4j.system.service.impl;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpInterface;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.cache.SystemSettingStore;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.constant.RoleConst;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.LoginException;
import com.maxkb4j.common.props.SystemProperties;
import com.maxkb4j.common.util.*;
import com.maxkb4j.system.cache.AuthCodeCache;
import com.maxkb4j.system.constant.UserLanguage;
import com.maxkb4j.system.dto.UserLoginDTO;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.mapper.UserMapper;
import com.maxkb4j.system.security.CaptchaSessionStore;
import com.maxkb4j.system.security.LoginAttemptLimiter;
import com.maxkb4j.system.security.PasswordService;
import com.maxkb4j.system.service.EmailService;
import com.maxkb4j.system.service.IUserInternalService;
import com.maxkb4j.system.service.IUserResourcePermissionInternalService;
import com.maxkb4j.system.vo.UserNameVO;
import com.maxkb4j.system.vo.UserProfileVO;
import com.maxkb4j.system.vo.UserVO;
import com.maxkb4j.user.constant.UserSource;
import com.maxkb4j.user.dto.PasswordDTO;
import com.maxkb4j.user.dto.UserDTO;
import com.maxkb4j.user.dto.UserQuery;
import jakarta.mail.MessagingException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.context.Context;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.*;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, UserEntity> implements IUserInternalService {

    private final EmailService emailService;
    private final StpInterface stpInterface;
    private final SystemProperties systemProperties;
    private final ClientIpResolver clientIpResolver;
    private final UserContext userContext;
    private final PasswordService passwordService;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final AuthCodeCache authCodeCache;
    private final IUserResourcePermissionInternalService userResourcePermissionService;
    private final UserTokenRevokeCache tokenRevokeCache;
    private final SystemSettingStore systemSettingStore;

    @Override
    public IPage<UserVO> selectUserPage(int page, int size, UserQuery dto) {
        Page<UserEntity> userPage = new Page<>(page, size);
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.isNotBlank(dto.getNickname())) {
            wrapper.like(UserEntity::getNickname, dto.getNickname());
        }
        if (StringUtils.isNotBlank(dto.getUsername())) {
            wrapper.like(UserEntity::getUsername, dto.getUsername());
        }
        if (StringUtils.isNotBlank(dto.getEmail())) {
            wrapper.like(UserEntity::getEmail, dto.getEmail());
        }
        if (Objects.nonNull(dto.getIsActive())) {
            wrapper.eq(UserEntity::getIsActive, dto.getIsActive());
        }
        wrapper.orderByDesc(UserEntity::getCreateTime);
        return BeanUtil.copyPage(this.page(userPage, wrapper), user -> {
            UserVO userVO = BeanUtil.copy(user, UserVO.class);
            Map<String, List<String>> roleWorkspace = new HashMap<>();
            roleWorkspace.put(user.getRole(), List.of("DEFAULT"));
            userVO.setRoleWorkspace(roleWorkspace);
            userVO.setRoleName(Set.of("USER"));
            return userVO;
        });
    }

    /**
     * 删除单个用户（管理端）。
     * <p>防护规则：
     * <ol>
     *   <li>管理员账号不可删除（含最后一个管理员兜底），避免系统失去管理入口；</li>
     *   <li>名下存在应用/知识库/模型/工具等自有资源时拒绝删除——knowledge/tool 的 user_id
     *       外键为 NO ACTION，直接删除必然触发约束异常，而级联删除用户资源会造成数据丢失，
     *       应由管理员先行删除或转移资源；</li>
     *   <li>删除前清理 user_resource_permission 与 application_api_key 引用数据；</li>
     *   <li>删除后撤销其存量登录令牌（stateless JWT 无法由 logout 使已签发令牌失效）。</li>
     * </ol>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserById(String userId) {
        UserEntity user = this.lambdaQuery()
                .select(UserEntity::getId, UserEntity::getRole)
                .eq(UserEntity::getId, userId)
                .one();
        if (Objects.isNull(user)) {
            return false;
        }
        if (RoleConst.ADMIN.equals(user.getRole())) {
            throw new ApiException("user.delete.admin.forbidden");
        }
        if (baseMapper.countOwnedResource(userId) > 0) {
            throw new ApiException("user.delete.resource.exists");
        }
        userResourcePermissionService.removeByUserIds(List.of(userId));
        baseMapper.deleteApplicationApiKeyByUserIds(List.of(userId));
        boolean removed = removeById(userId);
        if (removed) {
            tokenRevokeCache.revoke(userId);
        }
        return removed;
    }


    public String login(UserLoginDTO dto, HttpServletRequest request) {
        if (StringUtils.isNotBlank(dto.getEncryptedData())) {
            try {
                String encryptedData = dto.getEncryptedData();
                String text = RSAUtil.rsaLongDecrypt(encryptedData, systemSettingStore.getPrivateKey());
                dto = JSON.parseObject(text, UserLoginDTO.class);
            } catch (Exception e) {
                throw new LoginException("login.password.decrypt.error");
            }
        }
        if (StringUtils.isBlank(dto.getPassword())) {
            throw new LoginException("user.password.empty");
        }
        HttpSession session = request.getSession();
        // 多标签页可共存多个待验证验证码，任一次登录尝试都全部消费（一次性使用）
        List<String> sessionCaptchas = CaptchaSessionStore.drain(session);
        if (sessionCaptchas.isEmpty()) {
            throw new LoginException("login.captcha.expired");
        }
        String submittedCaptcha = dto.getCaptcha();
        boolean captchaMatched = StringUtils.isNotBlank(submittedCaptcha)
                && sessionCaptchas.stream().anyMatch(c -> c.equalsIgnoreCase(submittedCaptcha));
        if (!captchaMatched) {
            throw new LoginException("login.captcha.error");
        }
        String limiterKey = buildLimiterKey(dto.getUsername());
        loginAttemptLimiter.checkLocked(limiterKey);
        UserEntity userEntity = this.lambdaQuery()
                .select(UserEntity::getId, UserEntity::getIsActive, UserEntity::getLanguage, UserEntity::getPassword)
                .eq(UserEntity::getUsername, dto.getUsername())
                .eq(UserEntity::getSource, UserSource.LOCAL)
                .one();
        // 用户不存在与口令错误统一提示，避免用户名枚举
        if (Objects.isNull(userEntity) || !passwordService.matches(dto.getPassword(), userEntity.getPassword())) {
            loginAttemptLimiter.recordFailure(limiterKey);
            throw new LoginException("login.user.not.exists");
        }
        // 存量数据 is_active 可能为 NULL，视为未启用
        if (!Boolean.TRUE.equals(userEntity.getIsActive())) {
            throw new LoginException("login.user.disabled");
        }
        // 存量 MD5 口令验证通过后自动升级为 BCrypt
        if (passwordService.isLegacyHash(userEntity.getPassword())) {
            UserEntity upgrade = new UserEntity();
            upgrade.setId(userEntity.getId());
            upgrade.setPassword(passwordService.encode(dto.getPassword()));
            this.updateById(upgrade);
        }
        loginAttemptLimiter.recordSuccess(limiterKey);
        // 登录成功后立刻按用户表语言切换当前请求的返回消息
        LocaleContextHolder.setLocale(userEntity.getLanguage() != null && userEntity.getLanguage().toLowerCase().startsWith("en") ? Locale.US : Locale.SIMPLIFIED_CHINESE);
        StpKit.ADMIN.login(userEntity.getId());
        return StpKit.ADMIN.getTokenValue();
    }

    /**
     * 构建登录限流键：用户名 + 来源 IP，避免单一维度误伤。
     */
    private String buildLimiterKey(String username) {
        return StringUtils.defaultString(username) + "|" + clientIpResolver.getIp();
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean createUser(UserEntity user) {
        // 先尝试插入，利用数据库唯一约束兜底，避免并发竞态
        user.setRole(RoleConst.USER);
        user.setIsActive(true);
        user.setSource(UserSource.LOCAL);
        user.setLanguage(StringUtils.defaultIfBlank(user.getLanguage(), UserLanguage.ZH_CN));
        user.setPassword(passwordService.encode(user.getPassword()));
        try {
            return save(user);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一键冲突，解析并抛出友好提示
            if (e.getMessage() != null && e.getMessage().contains("username")) {
                throw new ApiException("user.username.exists");
            }
            if (e.getMessage() != null && e.getMessage().contains("email")) {
                throw new ApiException("user.email.exists");
            }
            throw new ApiException("user.create.failed");
        }
    }

    @Override
    public boolean updateUser(UserEntity user) {
        boolean updated = updateById(user);
        if (updated && Boolean.FALSE.equals(user.getIsActive())) {
            // stateless JWT 下 StpLogicJwtForStateless.logout 无法使已签发令牌失效，
            // 改由撤销缓存令该用户签发于禁用之前的令牌全部失效
            tokenRevokeCache.revoke(user.getId());
        }
        return updated;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createDefaultAdminUser() {
        String defaultPassword = systemProperties.getDefaultPassword();
        if (StringUtils.isBlank(defaultPassword)) {
            defaultPassword = generateRandomPassword(16);
            systemProperties.setDefaultPassword(defaultPassword);
            log.warn("==================================================================");
            Path passwordFile = writeInitialAdminPassword(defaultPassword);
            if (passwordFile != null) {
                // 口令写入本地受限文件，避免明文口令进入持久化日志
                log.warn("未配置 SYSTEM_DEFAULT_PASSWORD，已为默认管理员账号生成随机口令，保存于: {}", passwordFile);
                log.warn("请查看该文件并登录后及时修改口令（建议登录成功后删除该文件）；或通过环境变量 SYSTEM_DEFAULT_PASSWORD 配置固定默认口令");
            } else {
                log.warn("未配置 SYSTEM_DEFAULT_PASSWORD，已为默认管理员账号生成随机口令：{}", defaultPassword);
                log.warn("口令文件写入失败，仅在此处输出一次，请立即登录并修改；或通过环境变量 SYSTEM_DEFAULT_PASSWORD 配置固定默认口令");
            }
            log.warn("==================================================================");
        }
        UserEntity user = new UserEntity();
        user.setNickname("系统管理员");
        user.setUsername(systemProperties.getDefaultUsername());
        user.setPassword(passwordService.encode(defaultPassword));
        user.setRole(RoleConst.ADMIN);
        user.setIsActive(true);
        user.setSource(UserSource.LOCAL);
        user.setLanguage(UserLanguage.ZH_CN);
        user.setPhone(systemProperties.getDefaultPhone());
        user.setEmail(systemProperties.getDefaultEmail());
        save(user);
    }

    /**
     * 将初始管理员口令写入本地文件（权限仅限当前用户），避免明文口令进入持久化日志文件。
     *
     * @return 口令文件路径；写入失败时返回 null
     */
    private Path writeInitialAdminPassword(String password) {
        try {
            Path file = Paths.get(System.getProperty("user.home"), ".maxkb4j", "admin-initial-password.txt");
            Files.createDirectories(file.getParent());
            Files.writeString(file, password, StandardCharsets.UTF_8);
            try {
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            } catch (Exception ignored) {
                // Windows 等平台不支持 POSIX 权限或权限设置失败时忽略（尽力加固）
            }
            return file;
        } catch (IOException e) {
            log.error("写入初始管理员口令文件失败", e);
            return null;
        }
    }

    public UserProfileVO getUserProfileById(String userId) {
        UserEntity userEntity = this.lambdaQuery()
                .select(UserEntity::getId, UserEntity::getEmail, UserEntity::getPhone,
                        UserEntity::getNickname, UserEntity::getUsername, UserEntity::getPassword,
                        UserEntity::getRole, UserEntity::getIsActive, UserEntity::getSource,
                        UserEntity::getLanguage)
                .eq(UserEntity::getId, userId)
                .one();
        if (Objects.isNull(userEntity)) {
            throw new NotLoginException(I18nUtil.get("login.user.not.found"), "", "");
        }
        UserProfileVO user = BeanUtil.copy(userEntity, UserProfileVO.class);
        List<String> permissionList = stpInterface.getPermissionList(userId, null);
        Map<String, String> permissions = new HashMap<>();
        for (String permission : permissionList) {
            int index = permission.lastIndexOf(":");
            if (index < 0) {
                continue;
            }
            String key = permission.substring(0, index);
            // StpInterfaceImpl 已按位或合并位掩码并输出为十六进制，此处直接透传
            String value = permission.substring(index + 1);
            permissions.put(key, value);
        }
        user.setPermissions(permissions);
        user.setRoleName(Set.of(userEntity.getRole()));
        Set<String> role = new HashSet<>();
        role.add(userEntity.getRole());
        if (RoleConst.ADMIN.equals(userEntity.getRole())) {
            role.add(RoleConst.WORKSPACE_MANAGE + ":w:default");
        } else {
            role.add(RoleConst.USER + ":w:default");
        }
        user.setRole(role);
        List<Map<String, String>> roleInfo = new ArrayList<>();
        roleInfo.add(Map.of("roleId", "ADMIN", "roleName", "ADMIN"));
        user.setRoleInfo(roleInfo);
        List<Map<String, String>> workspaceList = new ArrayList<>();
        workspaceList.add(Map.of("id", "default", "name", "default"));
        user.setWorkspaceList(workspaceList);
        String defaultPassword = systemProperties.getDefaultPassword();
        user.setIsEditPassword(StringUtils.isNotBlank(defaultPassword)
                && passwordService.matches(defaultPassword, userEntity.getPassword()));
        return user;
    }

    public Boolean sendEmailCode(String email, String subject) {
        // 发送频控，防止无限轰炸
        if (!authCodeCache.canSend(email)) {
            throw new ApiException("auth.code.send.too.frequent");
        }
        Context context = new Context();
        String code = generateCode();
        context.setVariable("code", code);
        authCodeCache.put(email, code);
        authCodeCache.recordSend(email);
        try {
            emailService.sendMessage(email, subject, "email_template", context);
        } catch (MessagingException e) {
            throw new ApiException(e.getMessage());
        }
        return true;
    }

    public boolean checkCode(String email, String code) {
        String codeCache = authCodeCache.getIfPresent(email);
        boolean isValid = Objects.equals(codeCache, code);
        // 验证成功后使验证码失效，防止重放攻击
        if (isValid) {
            authCodeCache.invalidate(email);
        }
        return isValid;
    }

    private String generateCode() {
        return String.format("%06d", new SecureRandom().nextInt(1000000));
    }

    /**
     * 生成随机口令：去除易混淆字符的大小写字母与数字。
     */
    private String generateRandomPassword(int length) {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    public boolean resetPassword(PasswordDTO dto) {
        if (Objects.equals(dto.getPassword(), dto.getRePassword())) {
            UserEntity userEntity = new UserEntity();
            String userId = userContext.getUserId();
            userEntity.setId(userId);
            userEntity.setPassword(passwordService.encode(dto.getPassword()));
            boolean updated = updateById(userEntity);
            if (updated) {
                // 重置口令后撤销存量令牌，要求各端使用新口令重新登录
                tokenRevokeCache.revoke(userId);
            }
            return updated;
        }
        return false;
    }

    /**
     * 批量删除用户（管理端）。
     * <p>仅删除 USER 角色成员（管理员账号跳过，与既有行为一致）；任一用户名下存在
     * 自有资源时整体失败并回滚；删除前统一清理 user_resource_permission 与
     * application_api_key 引用数据，删除后撤销存量令牌。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchDelete(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        List<UserEntity> users = this.lambdaQuery()
                .select(UserEntity::getId, UserEntity::getRole)
                .eq(UserEntity::getRole, RoleConst.USER)
                .in(UserEntity::getId, ids)
                .list();
        if (users.isEmpty()) {
            return false;
        }
        List<String> userIds = users.stream().map(UserEntity::getId).toList();
        for (String userId : userIds) {
            if (baseMapper.countOwnedResource(userId) > 0) {
                throw new ApiException("user.delete.resource.exists");
            }
        }
        userResourcePermissionService.removeByUserIds(userIds);
        baseMapper.deleteApplicationApiKeyByUserIds(userIds);
        boolean removed = true;
        for (String userId : userIds) {
            removed &= removeById(userId);
        }
        if (removed) {
            tokenRevokeCache.revokeAll(userIds);
        }
        return removed;
    }

    public boolean updatePassword(String id, PasswordDTO dto) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setPassword(passwordService.encode(dto.getPassword()));
        boolean updated = updateById(user);
        if (updated) {
            // 管理员重置口令后撤销存量令牌，旧口令签发的登录态立即失效
            tokenRevokeCache.revoke(id);
        }
        return updated;
    }

    public boolean updateLanguage(UserEntity user) {
        String userId = userContext.getUserId();
        user.setId(userId);
        return updateById(user);
    }


    public Set<String> getRoleById(String id) {
        UserEntity user = this.lambdaQuery().select(UserEntity::getRole).eq(UserEntity::getId, id).one();
        if (Objects.isNull(user)) {
            return Set.of();
        }
        return Set.of(user.getRole());
    }

    public Map<String, String> getNicknameMap() {
        return this.lambdaQuery().select(UserEntity::getId, UserEntity::getNickname).list().stream()
                .collect(HashMap::new, (m, e) -> m.put(e.getId(), e.getNickname()), HashMap::putAll);
    }

    public List<UserNameVO> listActiveUserNames(String nickname) {
        List<UserEntity> userList = this.lambdaQuery()
                .eq(UserEntity::getIsActive, true)
                .like(StringUtils.isNotBlank(nickname), UserEntity::getNickname, nickname)
                .list();
        return BeanUtil.copyList(userList, UserNameVO.class);
    }

    public List<UserEntity> listActiveMembers() {
        return this.lambdaQuery()
                .eq(UserEntity::getRole, RoleConst.USER)
                .eq(UserEntity::getIsActive, true)
                .list();
    }

    @Override
    public String getUsername(String userId) {
        List<UserEntity> list = this.lambdaQuery().select(UserEntity::getUsername).eq(UserEntity::getId, userId).list();
        return list.isEmpty() ? "" : list.getFirst().getUsername();
    }

    public String getNickname(String userId) {
        List<UserEntity> list = this.lambdaQuery().select(UserEntity::getNickname).eq(UserEntity::getId, userId).list();
        return list.isEmpty() ? "" : list.getFirst().getNickname();
    }

    public String getEmail(String userId) {
        List<UserEntity> list = this.lambdaQuery().select(UserEntity::getEmail).eq(UserEntity::getId, userId).list();
        return list.isEmpty() ? "" : list.getFirst().getEmail();
    }

    @Override
    public String getLanguage(String userId) {
        List<UserEntity> list = this.lambdaQuery().select(UserEntity::getLanguage).eq(UserEntity::getId, userId).list();
        return list.isEmpty() ? "" : list.getFirst().getLanguage();
    }

    @Override
    public UserDTO getByUsernameOrEmail(String username, String email) {
        UserEntity user = this.lambdaQuery()
                .and(i -> i.eq(UserEntity::getUsername, username)
                        .or()
                        .eq(UserEntity::getEmail, email))
                .last("limit 1")
                .one();
        return user == null ? null : BeanUtil.copy(user, UserDTO.class);
    }

    @Override
    public void saveDTO(UserDTO user) {
        super.save(BeanUtil.copy(user, UserEntity.class));
    }

    @Override
    public IPage<UserDTO> pageList(String role, int current, int size, UserQuery query) {
        Page<UserEntity> userPage = new Page<>(current, size);
        LambdaQueryWrapper<UserEntity> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(UserEntity::getRole, role);
        wrapper.like(StringUtils.isNotBlank(query.getNickname()), UserEntity::getNickname, query.getNickname());
        wrapper.like(StringUtils.isNotBlank(query.getUsername()), UserEntity::getUsername, query.getUsername());
        wrapper.orderByDesc(UserEntity::getCreateTime);
        return BeanUtil.copyPage(this.page(userPage, wrapper), user -> {
            UserDTO dto = BeanUtil.copy(user, UserDTO.class);
            dto.setWorkspaceName("默认空间");
            return dto;
        });
    }

    @Override
    public Boolean removeMember(String role, String id) {
        return this.lambdaUpdate().set(UserEntity::getRole, null).eq(UserEntity::getId, id).update();
    }


    @Override
    public boolean existsUsers() {
        return super.count()>0;
    }
}
