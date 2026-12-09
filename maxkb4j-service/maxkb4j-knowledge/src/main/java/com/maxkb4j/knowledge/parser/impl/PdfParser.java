package com.maxkb4j.knowledge.parser.impl;

import com.benjaminwan.ocrlibrary.OcrResult;
import com.maxkb4j.common.exception.FileLimitExceededException;
import com.maxkb4j.knowledge.parser.DocumentParser;
import com.maxkb4j.oss.service.IOssService;
import io.github.mymonstercat.Model;
import io.github.mymonstercat.ocr.InferenceEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.opendataloader.pdf.api.Config;
import org.opendataloader.pdf.api.OpenDataLoaderPDF;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 基于 OpenDataLoader PDF 的 PDF 解析器。
 * <p>
 * OpenDataLoader 通过临时目录输出 Markdown 和图片，所有中间状态都随本次调用创建，
 * 组件本身保持无状态，可安全并发调用。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class PdfParser implements DocumentParser {

    private static final String PDF_FILE_NAME = "document.pdf";
    private static final String MARKDOWN_FILE_NAME = "document.md";
    private static final String IMAGE_DIR_NAME = "images";
    private static final int BUFFER_SIZE = 8192;
    private static final Pattern MARKDOWN_IMAGE_PATTERN = Pattern.compile("!\\[([^\\]]*)\\]\\(([^)]+)\\)");
    private static final InferenceEngine OCR_ENGINE = InferenceEngine.getInstance(Model.ONNX_PPOCR_V4);
    /**
     * 单页有效文本字符数低于该阈值时视为扫描页
     */
    private static final int MIN_TEXT_CHARS_PER_PAGE = 10;

    private final IOssService ossService;

    /**
     * 单个 PDF 允许的最大尺寸（MB），超限立即拒绝解析，避免超大文件耗尽内存。
     */
    @Value("${knowledge.pdf.max-size-mb:100}")
    private int maxPdfSizeMb;

    @Override
    public List<String> getExtensions() {
        return List.of(".pdf");
    }

    @Override
    public String handle(InputStream inputStream) {
        if (inputStream == null) {
            return "";
        }
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("opendataloader-pdf-");
            Path pdfPath = workDir.resolve(PDF_FILE_NAME);
            writeBounded(inputStream, pdfPath);

            if (isScannedPdf(pdfPath)) {
                log.info("PDF 全部为扫描页，改用 OCR 引擎提取文本");
                return ocrScannedPdf(pdfPath, workDir);
            }

            Path imageDir = workDir.resolve(IMAGE_DIR_NAME);
            Files.createDirectories(imageDir);

            Config config = createConfig(workDir, imageDir);
            OpenDataLoaderPDF.processFile(pdfPath.toString(), config);

            Path markdownPath = workDir.resolve(MARKDOWN_FILE_NAME);
            if (!Files.isRegularFile(markdownPath)) {
                throw new IOException("OpenDataLoader did not generate markdown output");
            }
            String markdown = Files.readString(markdownPath, StandardCharsets.UTF_8);
            return replaceImageLinks(markdown, imageDir);
        } catch (IOException e) {
            throw new RuntimeException("Failed to parse PDF with OpenDataLoader", e);
        } finally {
            deleteRecursively(workDir);
        }
    }

    /**
     * 判断 PDF 是否整份为扫描件：逐页检查可提取文本，只有所有页面都没有有效文本才算扫描件。
     */
    private static boolean isScannedPdf(Path pdfPath) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            int pageCount = document.getNumberOfPages();
            if (pageCount == 0) {
                return false;
            }
            for (int page = 1; page <= pageCount; page++) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(document);
                if (text.replaceAll("\\s+", "").length() >= MIN_TEXT_CHARS_PER_PAGE) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * 逐页渲染为图片后通过本地推理引擎识别文本，临时图片随 workDir 一起清理。
     */
    private static String ocrScannedPdf(Path pdfPath, Path workDir) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfPath.toFile())) {
            PDFRenderer renderer = new PDFRenderer(document);
            StringBuilder fullText = new StringBuilder();
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                BufferedImage image = renderer.renderImage(i);
                Path pageImage = workDir.resolve("ocr_page_" + i + ".png");
                ImageIO.write(image, "png", pageImage.toFile());
                OcrResult result;
                // 引擎为 JNI 原生静态实例，非线程安全，必须串行调用
                synchronized (OCR_ENGINE) {
                    result = OCR_ENGINE.runOcr(pageImage.toString());
                }
                if (result != null && result.getStrRes() != null) {
                    fullText.append(result.getStrRes()).append("\n\n");
                }
                Files.deleteIfExists(pageImage);
            }
            return fullText.toString().trim();
        }
    }

    private Config createConfig(Path workDir, Path imageDir) {
        Config config = new Config();
        config.setOutputFolder(workDir.toString());
        config.setGenerateMarkdown(true);
        config.setGenerateHtml(false);
        config.setGeneratePDF(false);
        config.setGenerateJSON(false);
        config.setGenerateText(false);
        config.setAddImageToMarkdown(true);
        config.setImageOutput(Config.IMAGE_OUTPUT_EXTERNAL);
        config.setImageFormat(Config.IMAGE_FORMAT_PNG);
        config.setImageDir(imageDir.toString());
        config.setReadingOrder(Config.READING_ORDER_XYCUT);
        return config;
    }

    /**
     * 限量写入输入流：累计字节数一旦超过上限立即中止，避免先把超大文件完整读入内存。
     */
    private void writeBounded(InputStream inputStream, Path target) throws IOException {
        long limitBytes = maxPdfSizeMb * 1024L * 1024L;
        long total = 0;
        byte[] chunk = new byte[BUFFER_SIZE];
        try (OutputStream outputStream = Files.newOutputStream(target)) {
            int read;
            while ((read = inputStream.read(chunk)) != -1) {
                if (read > limitBytes - total) {
                    throw new FileLimitExceededException("common.file.limit.size.exceeded", maxPdfSizeMb);
                }
                outputStream.write(chunk, 0, read);
                total += read;
            }
        }
    }

    /**
     * 将 OpenDataLoader 生成的相对图片路径替换为 OSS URL。
     */
    private String replaceImageLinks(String markdown, Path imageDir) {
        Matcher matcher = MARKDOWN_IMAGE_PATTERN.matcher(markdown);
        StringBuilder result = new StringBuilder();
        Map<String, String> uploadedUrls = new HashMap<>();
        Path absoluteImageDir = imageDir.toAbsolutePath().normalize();
        Path markdownDir = absoluteImageDir.getParent();

        while (matcher.find()) {
            String original = matcher.group();
            String altText = matcher.group(1);
            String link = matcher.group(2);
            Path imagePath = resolveImagePath(link, markdownDir, absoluteImageDir);
            if (imagePath == null) {
                appendReplacement(matcher, result, original);
                continue;
            }

            String fileName = imagePath.getFileName().toString();
            String url = uploadedUrls.computeIfAbsent(fileName, name -> uploadImage(imagePath, name));
            if (url == null) {
                appendReplacement(matcher, result, original);
                continue;
            }
            appendReplacement(matcher, result, "![" + altText + "](" + url + ")");
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static void appendReplacement(Matcher matcher, StringBuilder result, String replacement) {
        matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
    }

    private String uploadImage(Path imagePath, String fileName) {
        try {
            return ossService.uploadAndGetFileUrl(fileName, Files.readAllBytes(imagePath));
        } catch (IOException e) {
            log.warn("PDF 图片上传失败，保留原始链接: {}", fileName, e);
            return null;
        }
    }

    private static Path resolveImagePath(String link, Path markdownDir, Path imageDir) {
        try {
            Path candidate = Path.of(link);
            Path resolved = candidate.isAbsolute()
                    ? candidate.normalize()
                    : markdownDir.resolve(candidate).normalize();
            if (!resolved.startsWith(imageDir) || !Files.isRegularFile(resolved)) {
                return null;
            }
            return resolved;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void deleteRecursively(Path workDir) {
        if (workDir == null || !Files.exists(workDir)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(workDir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    log.warn("清理 PDF 临时文件失败: {}", path, e);
                }
            });
        } catch (IOException e) {
            log.warn("清理 PDF 临时目录失败: {}", workDir, e);
        }
    }
}
