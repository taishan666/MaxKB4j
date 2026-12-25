package com.maxkb4j.knowledge.split;

import org.apache.commons.lang3.StringUtils;

/**
 * Markdown 文本清洗：折叠多余空白、移除标题符号；原子块内容不受影响。
 */
public final class MarkdownTextCleaner {

    private MarkdownTextCleaner() {
    }

    public static String normalize(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n').replace("\0", "");
    }

    /**
     * 清理多余空格与空行，并移除 Markdown 标题符号。
     */
    public static String clean(String input) {
        if (StringUtils.isEmpty(input)) {
            return "";
        }
        String result = MarkdownPatterns.MULTIPLE_SPACES.matcher(input).replaceAll(" ");
        result = MarkdownPatterns.MULTIPLE_NEWLINES.matcher(result).replaceAll("\n");
        result = MarkdownPatterns.MARKDOWN_HEADER.matcher(result).replaceAll("");
        return result.trim();
    }

    public static String cleanTitle(String input) {
        return MarkdownPatterns.MARKDOWN_HEADER.matcher(input).replaceAll("").trim();
    }

    /**
     * 与 MaxKB Python filter_special_char 保持一致，只作用于普通文本。
     */
    public static String filterSpecialChars(String content) {
        if (StringUtils.isEmpty(content)) {
            return "";
        }
        String result = MarkdownPatterns.MULTIPLE_NEWLINES.matcher(content).replaceAll("\n");
        result = MarkdownPatterns.MULTIPLE_SPACES.matcher(result).replaceAll(" ");
        result = MarkdownPatterns.HASHES.matcher(result).replaceAll("");
        result = MarkdownPatterns.MULTIPLE_TABS.matcher(result).replaceAll("");
        return result.trim();
    }

    public static String cleanTitleLikePython(String title) {
        return title.replace("#", "").replace("\n", "").replace("\r", "").replace("\\s", "");
    }

    /**
     * 清洗文本但跳过原子块，避免代码缩进与引用结构被空格/空行折叠破坏。
     */
    public static String cleanPreservingBlocks(String content) {
        if (StringUtils.isEmpty(content)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (TextSegment segment : MarkdownBlockSplitter.split(content)) {
            String piece = segment.atomic() ? segment.content() : clean(segment.content());
            if (piece.isEmpty()) {
                continue;
            }
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
                sb.append('\n');
            }
            sb.append(piece);
        }
        return sb.toString().trim();
    }
}
