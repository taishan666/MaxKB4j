package com.maxkb4j.knowledge.util;

import com.benjaminwan.ocrlibrary.OcrResult;
import io.github.mymonstercat.Model;
import io.github.mymonstercat.ocr.InferenceEngine;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 本地 PP-OCR V4 识别工具，供需要识别扫描件的解析器复用。
 */
public final class OcrUtil {

    /**
     * 引擎为 JNI 原生实例，非线程安全，必须串行调用
     */
    private static final Object OCR_LOCK = new Object();

    private OcrUtil() {
    }

    /**
     * 逐页渲染为图片后识别文本，临时图片写入 workDir 并在识别后立即删除。
     *
     * @param document 待识别的 PDF 文档
     * @param workDir  存放临时页面图片的目录，调用方负责其生命周期
     * @return 识别出的全文
     */
    public static String ocr(PDDocument document, Path workDir) throws IOException {
        InferenceEngine engine = OcrEngineHolder.INSTANCE;
        PDFRenderer renderer = new PDFRenderer(document);
        StringBuilder fullText = new StringBuilder();
        for (int i = 0; i < document.getNumberOfPages(); i++) {
            BufferedImage image = renderer.renderImage(i);
            Path pageImage = workDir.resolve("ocr_page_" + i + ".png");
            ImageIO.write(image, "png", pageImage.toFile());
            OcrResult result;
            synchronized (OCR_LOCK) {
                result = engine.runOcr(pageImage.toString());
            }
            if (result != null && result.getStrRes() != null) {
                fullText.append(result.getStrRes()).append("\n\n");
            }
            Files.deleteIfExists(pageImage);
        }
        return fullText.toString().trim();
    }

    /**
     * 持有者模式延迟加载：原生模型体积大，只在真的需要识别时才初始化，
     * 初始化失败也不会连带普通文本 PDF 无法解析。
     */
    private static final class OcrEngineHolder {
        private static final InferenceEngine INSTANCE = InferenceEngine.getInstance(Model.ONNX_PPOCR_V4);
    }
}
