package com.maxkb4j.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.constant.ChatUserAuth;
import com.maxkb4j.common.constant.LoginType;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.util.I18nUtil;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.dto.ResetPasswordDTO;
import com.maxkb4j.system.dto.UserLoginDTO;
import com.maxkb4j.system.entity.UserEntity;
import com.maxkb4j.system.security.CaptchaSessionStore;
import com.maxkb4j.system.security.PasswordService;
import com.maxkb4j.system.service.IUserService;
import com.wf.captcha.SpecCaptcha;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Objects;

/**
 * @author tarzan
 * @date 2024-12-25 11:17:00
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
@RequiredArgsConstructor
public class AuthController {

    private final IUserService userService;
    private final PasswordService passwordService;
    private final UserContext userContext;
    private final UserTokenRevokeCache tokenRevokeCache;

    @PostMapping("/user/login")
    public R<Map<String,String>> login(@Valid @RequestBody UserLoginDTO dto, HttpServletRequest request) {
        return R.data(Map.of(ChatUserAuth.TOKEN,userService.login(dto, request)));
    }

    @GetMapping("/user/captcha")
    public R<Map<String, String>> captcha(HttpServletRequest request) {
        SpecCaptcha specCaptcha = new SpecCaptcha(130, 48, 4);
        String verCode = specCaptcha.text().toLowerCase();
        //  将验证码存入 session（多标签页共存，后取不覆盖先取）
        CaptchaSessionStore.store(request.getSession(), verCode);
        // 将key和base64返回给前端
        return R.data(Map.of("captcha", specCaptcha.toBase64()));
    }

    @PostMapping("/user/send_email")
    public R<Boolean> sendEmail(@Valid @RequestBody ResetPasswordDTO dto) {
        return R.status(userService.sendEmailCode(dto.getEmail(), I18nUtil.get("email.subject.forget.password")));
    }


    @PostMapping("/user/check_code")
    public R<Boolean> checkCode(@Valid @RequestBody ResetPasswordDTO dto) {
        return R.status(userService.checkCode(dto.getEmail(), dto.getCode()));
    }

    @SaCheckLogin(type = LoginType.ADMIN)
    @PostMapping("/user/rePassword")
    public R<Boolean> rePassword(@Valid @RequestBody ResetPasswordDTO dto) {
        String password = dto.getPassword();
        String rePassword = dto.getRePassword();
        if (Objects.equals(password, rePassword)) {
            String userId = userContext.getUserId();
            // 验证旧口令，防止未授权修改
            UserEntity currentUser = userService.lambdaQuery()
                    .select(UserEntity::getPassword)
                    .eq(UserEntity::getId, userId)
                    .one();
            if (currentUser == null || !passwordService.matches(dto.getOldPassword(), currentUser.getPassword())) {
                return R.fail(400, "auth.password.old.incorrect");
            }
            UserEntity user = new UserEntity();
            user.setId(userId);
            user.setPassword(passwordService.encode(password));
            boolean updated = userService.updateById(user);
            if (updated) {
                // stateless JWT 下 logout 无法使已签发令牌失效，修改口令后撤销存量令牌
                tokenRevokeCache.revoke(userId);
            }
            return R.status(updated);
        }
        return R.status(false);
    }

    @SaCheckLogin(type = LoginType.ADMIN)
    @PostMapping("/user/logout")
    public R<Boolean> logout() {
        if (StpKit.ADMIN.isLogin()) {
            // stateless JWT 下 logout 只能清当前请求的 storage/cookie，无法作废已签发令牌；
            // 撤销该用户存量令牌，避免退出登录后令牌仍可被重放复用
            tokenRevokeCache.revoke(userContext.getUserId());
            StpKit.ADMIN.logout();
        }
        return R.status(true);
    }

}
