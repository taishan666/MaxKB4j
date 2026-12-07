package com.maxkb4j.oss.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 回归测试：内联预览判断必须先剥离 Content-Type 参数，否则 SVG 可借 ; charset=utf-8 绕过排除规则形成存储型 XSS。
 */
class FileResponseHelperTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "image/svg+xml",
            "image/svg+xml; charset=utf-8",
            "image/svg+xml;charset=utf-8",
            "IMAGE/SVG+XML; charset=UTF-8",
            " image/svg+xml ; charset=utf-8",
            "image/svg+xml;"
    })
    void rejectsSvgRegardlessOfParameters(String contentType) {
        assertThat(FileResponseHelper.isPreviewAble(contentType)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "image/png",
            "image/png; charset=utf-8",
            "image/jpeg",
            "application/pdf",
            "application/pdf; charset=utf-8",
            "IMAGE/PNG"
    })
    void allowsPreviewableTypes(String contentType) {
        assertThat(FileResponseHelper.isPreviewAble(contentType)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "text/html",
            "text/html; charset=utf-8",
            "application/xhtml+xml",
            "application/javascript",
            "application/octet-stream",
            "",
            "   ",
            ";"
    })
    void rejectsNonPreviewableTypes(String contentType) {
        assertThat(FileResponseHelper.isPreviewAble(contentType)).isFalse();
    }

    @Test
    void rejectsNull() {
        assertThat(FileResponseHelper.isPreviewAble(null)).isFalse();
    }
}
