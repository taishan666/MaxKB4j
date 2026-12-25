package com.maxkb4j.knowledge.split;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 段落内容的二次切分：按 childLength 把段落内容切成子块。
 * 先把 Markdown 图片（含被链接包裹的图片）从文本中全部提取出来，剩余文本按 childLength 切分，
 * 提取出的图片各自单独成一个子块并追加到结果末尾；
 * 原子块（围栏代码块、引用块、表格）整体作为一个子块，行内语法（链接/行内代码）不被切断。
 */
public final class ChildChunkSplitter {

    private ChildChunkSplitter() {
    }

    public static List<String> split(String content, int childLimit) {
        List<String> chunks = new ArrayList<>();
        if (StringUtils.isBlank(content)) {
            return chunks;
        }
        InlineSyntaxMask mask = new InlineSyntaxMask(content);
        List<String> images = new ArrayList<>();
        for (TextSegment segment : MarkdownBlockSplitter.split(content)) {
            if (segment.atomic()) {
                addIfNotBlank(chunks, segment.content());
                continue;
            }
            StringBuilder textWithoutImages = new StringBuilder();
            for (InlineSyntaxMask.Piece piece : mask.splitImages(segment.content())) {
                if (piece.image()) {
                    images.add(piece.text());
                } else {
                    textWithoutImages.append(piece.text());
                }
            }
            for (String chunk : ParagraphSplitter.split(textWithoutImages.toString(), childLimit, true)) {
                addIfNotBlank(chunks, chunk);
            }
        }
        for (String image : images) {
            addIfNotBlank(chunks, image);
        }
        return mask.restoreAll(chunks);
    }

    private static void addIfNotBlank(List<String> chunks, String text) {
        if (StringUtils.isNotBlank(text)) {
            chunks.add(text.trim());
        }
    }
}
