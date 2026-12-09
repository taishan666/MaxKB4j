package com.maxkb4j.system.controller;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.SaTokenContextForThreadLocalStorage;
import cn.dev33.satoken.context.model.SaRequest;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.context.model.SaStorage;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.cache.UserTokenRevokeCache;
import com.maxkb4j.common.context.UserContext;
import com.maxkb4j.common.util.StpKit;
import com.maxkb4j.system.security.PasswordService;
import com.maxkb4j.system.service.IUserInternalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 登出撤销令牌测试：stateless JWT 下 logout 只能清当前请求的 storage/cookie，
 * 已签发令牌必须经撤销缓存作废，否则退出登录后令牌仍可被重放。
 */
class AuthControllerTest {

    private static final String USER_ID = "admin-1";
    private static final String SECRET = "test-secret-key-for-logout-revoke";

    private UserTokenRevokeCache tokenRevokeCache;
    private UserContext userContext;
    private AuthController authController;

    private SaTokenConfig originalAdminConfig;
    private SaTokenContext originalContext;

    @BeforeEach
    void setUp() {
        originalAdminConfig = StpKit.ADMIN.getConfig();
        originalContext = SaManager.getSaTokenContext();

        SaTokenConfig config = new SaTokenConfig();
        config.setJwtSecretKey(SECRET);
        config.setTimeout(86400);
        config.setIsReadCookie(false);
        StpKit.ADMIN.setConfig(config);
        SaManager.setSaTokenContext(new SaTokenContextForThreadLocal());
        SaTokenContextForThreadLocalStorage.setBox(mock(SaRequest.class), mock(SaResponse.class), new MapStorage());

        tokenRevokeCache = mock(UserTokenRevokeCache.class);
        userContext = mock(UserContext.class);
        authController = new AuthController(
                mock(IUserInternalService.class),
                mock(PasswordService.class),
                userContext,
                tokenRevokeCache);
    }

    @AfterEach
    void tearDown() {
        SaTokenContextForThreadLocalStorage.clearBox();
        SaManager.setSaTokenContext(originalContext);
        StpKit.ADMIN.setConfig(originalAdminConfig);
    }

    @Test
    void logout_revokesIssuedTokens() {
        StpKit.ADMIN.login(USER_ID);
        when(userContext.getUserId()).thenReturn(USER_ID);

        R<Boolean> result = authController.logout();

        assertThat(result.getData()).isTrue();
        verify(tokenRevokeCache).revoke(USER_ID);
    }

    @Test
    void logout_withoutLogin_doesNotRevoke() {
        R<Boolean> result = authController.logout();

        assertThat(result.getData()).isTrue();
        verify(tokenRevokeCache, never()).revoke(USER_ID);
        verifyNoInteractions(userContext);
    }

    private static final class MapStorage implements SaStorage {

        private final Map<String, Object> data = new HashMap<>();

        @Override
        public Object getSource() {
            return data;
        }

        @Override
        public Object get(String key) {
            return data.get(key);
        }

        @Override
        public SaStorage set(String key, Object value) {
            data.put(key, value);
            return this;
        }

        @Override
        public SaStorage delete(String key) {
            data.remove(key);
            return this;
        }
    }
}
