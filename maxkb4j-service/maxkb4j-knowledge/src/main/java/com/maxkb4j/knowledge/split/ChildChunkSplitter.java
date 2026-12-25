package com.maxkb4j.knowledge.split;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 段落内容的二次切分：按 childLength 把段落内容切成子块。
 * Markdown 图片（含被链接包裹的图片）各自单独成一个子块，其余文本按 childLength 切分；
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
        for (TextSegment segment : MarkdownBlockSplitter.split(content)) {
            if (segment.atomic()) {
                addIfNotBlank(chunks, segment.content());
                continue;
            }
            for (InlineSyntaxMask.Piece piece : mask.splitImages(segment.content())) {
                if (piece.image()) {
                    addIfNotBlank(chunks, piece.text());
                    continue;
                }
                for (String chunk : ParagraphSplitter.split(piece.text(), childLimit, true)) {
                    addIfNotBlank(chunks, chunk);
                }
            }
        }
        return mask.restoreAll(chunks);
    }

    private static void addIfNotBlank(List<String> chunks, String text) {
        if (StringUtils.isNotBlank(text)) {
            chunks.add(text.trim());
        }
    }
}
