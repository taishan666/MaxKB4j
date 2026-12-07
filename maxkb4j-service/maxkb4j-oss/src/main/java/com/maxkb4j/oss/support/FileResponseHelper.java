package com.maxkb4j.oss.support;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * OSS 文件 HTTP 响应处理工具类。
 * <p>
 * 将文件下载/预览的响应头设置、内联预览判断、流写入等与具体存储实现无关的
 * 通用逻辑集中处理，使各 {@code IOssService} 实现只需关注自身的文件读取逻辑，
 * 避免在多个实现中重复编写 HTTP 响应代码。
 */
public final class FileResponseHelper {

    /**
     * 无法识别类型时的默认 Content-Type。
     */
    public static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    /**
     * SVG 媒体类型，可内嵌脚本，禁止内联预览。
     */
    private static final String SVG_MEDIA_TYPE = "image/svg+xml";

    /**
     * PDF 媒体类型，支持内联预览。
     */
    private static final String PDF_MEDIA_TYPE = "application/pdf";

    private FileResponseHelper() {
    }

    /**
     * 判断给定 Content-Type 是否支持浏览器内联预览。
     * <p>
     * 注意：SVG（image/svg+xml）可内嵌脚本，若以 inline 返回会形成同源存储 XSS，
     * 因此排除在预览白名单之外，强制走附件下载。比较前必须先剥离 {@code ; charset=...}
     * 等参数并归一化，否则 {@code image/svg+xml; charset=utf-8} 会绕过排除规则。
     * </p>
     */
    public static boolean isPreviewAble(String contentType) {
        String mediaType = extractMediaType(contentType);
        if (mediaType == null || SVG_MEDIA_TYPE.equals(mediaType)) {
            return false;
        }
        return mediaType.startsWith("image/") || PDF_MEDIA_TYPE.equals(mediaType);
    }

    /**
     * 剥离参数并归一化出媒体类型主体，无法识别时返回 {@code null}。
     */
    private static String extractMediaType(String contentType) {
        if (contentType == null) {
            return null;
        }
        int semicolonIndex = contentType.indexOf(';');
        String mediaType = (semicolonIndex < 0 ? contentType : contentType.substring(0, semicolonIndex)).trim();
        return mediaType.isEmpty() ? null : mediaType.toLowerCase(Locale.ROOT);
    }

    /**
     * 根据文件名、Content-Type 与大小配置响应头。
     * <p>
     * 可预览类型使用 {@code inline}，其余类型以附件方式下载，文件名按 UTF-8 编码。
     * 同时添加 {@code X-Content-Type-Options: nosniff} 防止浏览器嗅探内容类型。
     * <b>必须在获取输出流之前调用。</b>
     *
     * @param response    HTTP 响应
     * @param filename    文件名（用于下载时的 Content-Disposition）
     * @param contentType 文件类型，为 {@code null} 时使用默认类型
     * @param length      文件大小（字节）
     */
    public static void configureHeaders(HttpServletResponse response, String filename,
                                        String contentType, long length) {
        String ct = (contentType != null) ? contentType : DEFAULT_CONTENT_TYPE;
        response.setContentType(ct);
        response.setHeader("X-Content-Type-Options", "nosniff");
        if (isPreviewAble(ct)) {
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "inline");
        } else {
            String encodedFileName = URLEncoder.encode(filename, StandardCharsets.UTF_8)
                    .replace("+", "%20");
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                    "attachment; filename*=UTF-8''" + encodedFileName);
        }
        response.setContentLengthLong(length);
    }

    /**
     * 将输入流写入响应输出流并刷新。调用方负责关闭输入流。
     */
    public static void writeStream(HttpServletResponse response, InputStream inputStream) throws IOException {
        try (OutputStream outputStream = response.getOutputStream()) {
            inputStream.transferTo(outputStream);
            outputStream.flush();
        }
    }
}
