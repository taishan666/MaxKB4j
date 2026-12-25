package com.maxkb4j.knowledge.split;

import java.util.regex.Pattern;

/**
 * Markdown 文本处理共用的预编译正则。
 */
public final class MarkdownPatterns {

    public static final Pattern MULTIPLE_SPACES = Pattern.compile(" +");
    public static final Pattern MULTIPLE_NEWLINES = Pattern.compile("\n{2,}");
    public static final Pattern MULTIPLE_TABS = Pattern.compile("\t+");
    public static final Pattern HASHES = Pattern.compile("#+");

    /**
     * 行首 1~6 个 # 后跟空格；避免破坏表格单元格、图片 alt/URL 中出现的 "# "。
     */
    public static final Pattern MARKDOWN_HEADER = Pattern.compile("(?m)^#{1,6} +");

    /**
     * 一次匹配 h1~h6 标题：group(2) 为 # 序列，group(3) 为标题文本。
     */
    public static final Pattern UNIFIED_HEADING = Pattern.compile("(?m)^((#{1,6})\\s+(.+))$");

    /**
     * 一级/二级标题：命中时作为新标题起点，不再与上级标题拼接。
     */
    public static final Pattern ROOT_HEADING = Pattern.compile("^#{1,2}\\s+.*$");

    private MarkdownPatterns() {
    }
}
