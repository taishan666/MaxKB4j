package com.maxkb4j.common.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.jwt.error.SaJwtErrorCode;
import cn.dev33.satoken.jwt.exception.SaJwtException;
import com.maxkb4j.common.api.R;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleSaJwtException_expiredTokenReturnsExpiredMessage() {
        SaJwtException exception = new SaJwtException("token expired")
                .setCode(SaJwtErrorCode.CODE_30204);
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleSaJwtException(exception, response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("auth.token.expired");
    }

    @Test
    void handleSaJwtException_invalidTokenReturnsInvalidMessage() {
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleSaJwtException(new SaJwtException("invalid token"), response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("auth.token.invalid");
    }

    @Test
    void handleNotLogin_expiredTokenReturnsExpiredMessage() {
        NotLoginException exception = new NotLoginException(
                NotLoginException.TOKEN_TIMEOUT_MESSAGE, "admin", NotLoginException.TOKEN_TIMEOUT);
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNotLogin(exception, response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("auth.token.expired");
    }

    @Test
    void handleNotLogin_invalidTokenReturnsInvalidMessage() {
        NotLoginException exception = new NotLoginException(
                NotLoginException.INVALID_TOKEN_MESSAGE, "admin", NotLoginException.INVALID_TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNotLogin(exception, response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("auth.token.invalid");
    }

    @Test
    void handleNotLogin_missingTokenReturnsNotLoginMessage() {
        NotLoginException exception = new NotLoginException(
                NotLoginException.NOT_TOKEN_MESSAGE, "admin", NotLoginException.NOT_TOKEN);
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNotLogin(exception, response);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(result.getCode()).isEqualTo(401);
        assertThat(result.getMessage()).isEqualTo("login.not.login");
    }

    @Test
    void handleNoResourceFoundException_adminApiRequestReturnsApiNotFound() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/api/unknown");
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/admin/api/unknown"), request, response);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(result.getCode()).isEqualTo(404);
        assertThat(result.getMessage()).isEqualTo("api.not.found");
    }

    @Test
    void handleNoResourceFoundException_chatApiRequestWithContextPathReturnsApiNotFound() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/maxkb/chat/api/unknown");
        request.setContextPath("/maxkb");
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.POST, "/chat/api/unknown"), request, response);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(result.getMessage()).isEqualTo("api.not.found");
    }

    @Test
    void handleNoResourceFoundException_staticRequestReturnsResourceNotFound() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/assets/index-abc123.js");
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/admin/assets/index-abc123.js"), request, response);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(result.getCode()).isEqualTo(404);
        assertThat(result.getMessage()).isEqualTo("resource.not.found");
    }

    @Test
    void handleNoResourceFoundException_similarPrefixIsNotTreatedAsApi() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/apixxx");
        MockHttpServletResponse response = new MockHttpServletResponse();

        R<String> result = handler.handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/admin/apixxx"), request, response);

        assertThat(result.getMessage()).isEqualTo("resource.not.found");
    }
}
