package com.maxkb4j.knowledge.split;

import com.maxkb4j.knowledge.dto.ParagraphSimple;

import java.util.ArrayList;
import java.util.List;

/**
 * Markdown 保护门面：切分前把内容拆成「原子块 + 已掩码的普通文本」，
 * 全部切分与清洗完成后统一还原，保证图片/链接/代码语法不被破坏。
 * 一次切分流程只创建一个实例，还原必须在流程末尾调用一次。
 */
public final class MarkdownProtector {

    private final InlineSyntaxMask mask;

    public MarkdownProtector(String document) {
        this.mask = new InlineSyntaxMask(document);
    }

    public List<TextSegment> protect(String content) {
        List<TextSegment> segments = new ArrayList<>();
        for (TextSegment segment : MarkdownBlockSplitter.split(content)) {
            segments.add(segment.atomic() ? segment : TextSegment.text(mask.mask(segment.content())));
        }
        return segments;
    }

    public void restore(List<ParagraphSimple> paragraphs) {
        mask.restore(paragraphs);
    }
}
