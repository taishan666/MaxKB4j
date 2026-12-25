package com.maxkb4j.knowledge.split;

/**
 * 文本片段：原子块（围栏代码块、引用块、表格）整体保留，普通文本可切分与清洗。
 */
public record TextSegment(boolean atomic, String content) {

    public static TextSegment text(String content) {
        return new TextSegment(false, content);
    }

    public static TextSegment block(String content) {
        return new TextSegment(true, content);
    }
}
