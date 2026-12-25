package com.maxkb4j.knowledge.split;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 识别 Markdown 原子块（围栏代码块、引用块、表格），把文本切成「原子块 + 普通文本」片段。
 * 原子块在切分与清洗过程中整体传递，不参与任何拆分决策。
 */
public final class MarkdownBlockSplitter {

    // GFM 表格分隔行：单元格为 -、:---、---:、:---:，至少含一个 |
    private static final Pattern TABLE_DELIMITER = Pattern.compile("\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?");
    // 围栏代码块起始行：最多 3 个空格缩进 + 至少 3 个 ` 或 ~
    private static final Pattern FENCE_OPEN = Pattern.compile("^ {0,3}(`{3,}|~{3,}).*$");
    // 引用块行：最多 3 个空格缩进 + >
    private static final Pattern QUOTE_LINE = Pattern.compile("^ {0,3}>.*$");

    // PDF 跨页提取的表格中间可能夹杂空行、页脚或单元格折行，容忍的连续非表格行数
    private static final int TABLE_GAP_TOLERANCE = 3;

    private MarkdownBlockSplitter() {
    }

    /**
     * 将文本按原子块与普通文本分段。逐行检测替代正则匹配，
     * 避免 (?sm).*? 惰性匹配在大文本上的回溯开销。
     */
    public static List<TextSegment> split(String content) {
        if (content == null || content.isEmpty()) {
            return Collections.singletonList(TextSegment.text(content));
        }
        // 快速检查：不含块级标记时一定没有原子块
        if (content.indexOf('|') < 0 && content.indexOf('`') < 0
                && content.indexOf('~') < 0 && content.indexOf('>') < 0) {
            return Collections.singletonList(TextSegment.text(content));
        }

        String[] lines = content.split("\n");
        List<TextSegment> segments = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        while (i < lines.length) {
            int blockEnd = codeFenceEnd(lines, i);
            if (blockEnd <= i) {
                blockEnd = quoteBlockEnd(lines, i);
            }
            if (blockEnd <= i) {
                blockEnd = tableBlockEnd(lines, i);
            }
            if (blockEnd > i) {
                if (!buffer.isEmpty()) {
                    segments.add(TextSegment.text(buffer.toString()));
                    buffer = new StringBuilder();
                }
                segments.add(TextSegment.block(joinLines(lines, i, blockEnd)));
                i = blockEnd;
            } else {
                buffer.append(lines[i]).append('\n');
                i++;
            }
        }

        if (!buffer.isEmpty()) {
            segments.add(TextSegment.text(buffer.toString()));
        }
        return segments;
    }

    private static String joinLines(String[] lines, int from, int to) {
        StringBuilder sb = new StringBuilder();
        for (int j = from; j < to; j++) {
            sb.append(lines[j]).append('\n');
        }
        return sb.toString();
    }

    private static boolean isTableDelimiter(String trimmedLine) {
        return trimmedLine.contains("|") && TABLE_DELIMITER.matcher(trimmedLine).matches();
    }

    /**
     * 返回从 start 开始的表格块结束下标（不含），不是表格时返回 start。
     * 判定：以 | 开头的行，或第 2 行为 GFM 分隔行的无前导管道表格。
     * PDF 跨页提取时表格中间会夹杂空行、页脚或单元格折行，这些行不立即终止表格：
     * 只有连续超过 {@link #TABLE_GAP_TOLERANCE} 行非表格行，或遇到标题/围栏/引用等
     * 块级标记时才结束；块尾的非表格行不计入表格。
     */
    private static int tableBlockEnd(String[] lines, int start) {
        String first = lines[start].trim();
        if (first.isEmpty() || !first.contains("|")) {
            return start;
        }
        boolean leadingPipe = first.startsWith("|") && first.indexOf('|', 1) > 0;
        boolean delimiter = start + 1 < lines.length && isTableDelimiter(lines[start + 1].trim());
        if (!leadingPipe && !delimiter) {
            return start;
        }
        int end = start + 1;
        int lastRow = start;
        int gap = 0;
        while (end < lines.length) {
            String trimmed = lines[end].trim();
            if (isTableRowLine(trimmed, leadingPipe)) {
                lastRow = end;
                gap = 0;
            } else if (startsNewBlock(trimmed) || ++gap > TABLE_GAP_TOLERANCE) {
                break;
            }
            end++;
        }
        return lastRow + 1;
    }

    private static boolean isTableRowLine(String trimmed, boolean leadingPipe) {
        if (trimmed.isEmpty() || trimmed.indexOf('|') < 0) {
            return false;
        }
        return !leadingPipe || trimmed.startsWith("|") || isTableDelimiter(trimmed);
    }

    private static boolean startsNewBlock(String trimmed) {
        return trimmed.startsWith("#")
                || FENCE_OPEN.matcher(trimmed).matches()
                || QUOTE_LINE.matcher(trimmed).matches();
    }

    /**
     * 返回围栏代码块结束下标（不含）；未闭合的围栏按 CommonMark 延伸到文末。
     */
    private static int codeFenceEnd(String[] lines, int start) {
        Matcher matcher = FENCE_OPEN.matcher(lines[start]);
        if (!matcher.matches()) {
            return start;
        }
        String marker = matcher.group(1);
        char fenceChar = marker.charAt(0);
        int end = start + 1;
        while (end < lines.length) {
            if (isClosingFence(lines[end], fenceChar, marker.length())) {
                return end + 1;
            }
            end++;
        }
        return lines.length;
    }

    private static boolean isClosingFence(String line, char fenceChar, int fenceLength) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == ' ') {
            if (++i > 3) {
                return false;
            }
        }
        int run = 0;
        while (i + run < line.length() && line.charAt(i + run) == fenceChar) {
            run++;
        }
        return run >= fenceLength && line.substring(i + run).trim().isEmpty();
    }

    private static int quoteBlockEnd(String[] lines, int start) {
        if (!QUOTE_LINE.matcher(lines[start]).matches()) {
            return start;
        }
        int end = start + 1;
        while (end < lines.length && QUOTE_LINE.matcher(lines[end]).matches()) {
            end++;
        }
        return end;
    }
}
