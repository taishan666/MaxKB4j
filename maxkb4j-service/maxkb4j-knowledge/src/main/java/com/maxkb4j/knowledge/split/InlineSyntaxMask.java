package com.maxkb4j.knowledge.split;

import com.maxkb4j.knowledge.dto.ParagraphSplit;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 行内受保护内容（图片/链接/图片链接/引用/行内代码/HTML 标签）的掩码器：
 * 切分与清洗前替换为占位符，完成后原样还原。
 * 占位符不含空格、换行与中英文标点，自定义 pattern 与句子切分都不会从中间切断。
 */
final class InlineSyntaxMask {

    private static final String PLACEHOLDER_PREFIX = "{{MD_";
    private static final String PLACEHOLDER_SUFFIX = "}}";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{MD_\\d+_\\d+}}");
    // 每个掩码器使用独立序号，避免不同掩码器的占位符互相覆盖
    private static final AtomicLong MASK_SEQ = new AtomicLong();

    // 引用式链接/图片定义行：[label]: dest "title"
    private static final String REFERENCE_DEFINITION_REGEX =
            " {0,3}\\[([^\\]\\n]+)\\]:[ \\t]*(?:<[^>\\n]*>|[^\\s<>\\n]+)(?:[ \\t]+(?:\"[^\"\\n]*\"|'[^'\\n]*'|\\([^)\\n]*\\)))?[ \\t]*";
    private static final Pattern REFERENCE_DEFINITION_LINE = Pattern.compile("^" + REFERENCE_DEFINITION_REGEX + "$");
    private static final Pattern REFERENCE_DEFINITION_SCAN =
            Pattern.compile("^" + REFERENCE_DEFINITION_REGEX + "$", Pattern.MULTILINE);
    // 自动链接 <scheme:...> 与 <email@example.com>
    private static final Pattern AUTOLINK =
            Pattern.compile("[A-Za-z][A-Za-z0-9+.\\-]*:[^\\s<>]*|[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+");

    private final long id = MASK_SEQ.incrementAndGet();
    private final Map<String, String> values = new LinkedHashMap<>();
    private final Set<String> definedLabels;

    InlineSyntaxMask(String document) {
        this.definedLabels = referenceLabels(document);
    }

    /**
     * 逐行替换行内受保护内容。所有行内语法都不跨行，因此按行处理可避免
     * 代码块中未配对的反引号与块外内容配对而吞掉大段文本。
     */
    String mask(String text) {
        if (StringUtils.isEmpty(text)
                || (text.indexOf('[') < 0 && text.indexOf('<') < 0 && text.indexOf('`') < 0)) {
            return text;
        }
        String[] lines = text.split("\n", -1);
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(maskLine(lines[i]));
        }
        return sb.toString();
    }

    void restore(List<ParagraphSplit> paragraphs) {
        if (values.isEmpty()) {
            return;
        }
        for (ParagraphSplit paragraph : paragraphs) {
            paragraph.setTitle(restoreText(paragraph.getTitle()));
            paragraph.setContent(restoreText(paragraph.getContent()));
        }
    }

    List<String> restoreAll(List<String> texts) {
        if (values.isEmpty()) {
            return texts;
        }
        List<String> restored = new ArrayList<>(texts.size());
        for (String text : texts) {
            restored.add(restoreText(text));
        }
        return restored;
    }

    /**
     * 按行内图片把文本切成「文本片段 + 图片单元」，图片单元保持原样并各自独立成段。
     * 被链接包裹的图片整体作为一个单元，避免拆散外层链接。返回的文本片段仍是掩码态，
     * 需由 {@link #restoreAll} 统一还原。
     */
    List<Piece> splitImages(String text) {
        List<Piece> pieces = new ArrayList<>();
        String masked = mask(text);
        Matcher matcher = PLACEHOLDER.matcher(masked);
        int cursor = 0;
        while (matcher.find()) {
            String original = values.get(matcher.group());
            if (original == null || !containsImage(original)) {
                continue;
            }
            pieces.add(new Piece(masked.substring(cursor, matcher.start()), false));
            pieces.add(new Piece(original, true));
            cursor = matcher.end();
        }
        pieces.add(new Piece(masked.substring(cursor), false));
        return pieces;
    }

    /**
     * 单元内是否存在图片语法；行内代码与转义字符中的 ! 不算图片。
     */
    private static boolean containsImage(String unit) {
        int i = 0;
        while (i < unit.length()) {
            char c = unit.charAt(i);
            if (c == '\\') {
                i += 2;
                continue;
            }
            if (c == '`') {
                int end = codeSpanEnd(unit, i);
                i = end < 0 ? i + 1 : end;
                continue;
            }
            if (c == '!' && i + 1 < unit.length() && unit.charAt(i + 1) == '[') {
                return true;
            }
            i++;
        }
        return false;
    }

    record Piece(String text, boolean image) {
    }

    private String put(String original) {
        String placeholder = PLACEHOLDER_PREFIX + id + "_" + values.size() + PLACEHOLDER_SUFFIX;
        values.put(placeholder, original);
        return placeholder;
    }

    private String restoreText(String text) {
        if (text == null || values.isEmpty() || text.indexOf(PLACEHOLDER_PREFIX) < 0) {
            return text;
        }
        Matcher matcher = PLACEHOLDER.matcher(text);
        StringBuilder sb = new StringBuilder(text.length());
        while (matcher.find()) {
            String value = values.get(matcher.group());
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value != null ? value : matcher.group()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String maskLine(String line) {
        // 引用定义整行保护，避免定义被切开或被清洗规则改动
        if (line.indexOf('[') >= 0 && REFERENCE_DEFINITION_LINE.matcher(line).matches()) {
            return put(line);
        }
        int cursor = 0;
        int search = 0;
        int length = line.length();
        StringBuilder sb = new StringBuilder(length);
        while (search < length) {
            int next = nextCandidate(line, search);
            if (next < 0) {
                break;
            }
            // "![...]" 的图片语法起点在 ! 上
            int start = (next > cursor && line.charAt(next - 1) == '!') ? next - 1 : next;
            int end = protectedEnd(line, start);
            if (end < 0) {
                search = next + 1;
                continue;
            }
            sb.append(line, cursor, start);
            sb.append(put(line.substring(start, end)));
            cursor = end;
            search = end;
        }
        sb.append(line, cursor, length);
        return sb.toString();
    }

    private static int nextCandidate(String line, int from) {
        int next = -1;
        for (char candidate : new char[]{'[', '<', '`'}) {
            int index = line.indexOf(candidate, from);
            if (index >= 0 && (next < 0 || index < next)) {
                next = index;
            }
        }
        return next;
    }

    /**
     * 返回 start 处受保护语法结束下标（不含）；不是合法语法时返回 -1。
     */
    private int protectedEnd(String line, int start) {
        char c = line.charAt(start);
        if (c == '`') {
            return codeSpanEnd(line, start);
        }
        if (c == '<') {
            return htmlEnd(line, start);
        }
        return linkEnd(line, start);
    }

    /**
     * 行内代码：与起始反引号等长的反引号串闭合。
     */
    private static int codeSpanEnd(String line, int start) {
        int run = 0;
        while (start + run < line.length() && line.charAt(start + run) == '`') {
            run++;
        }
        int i = start + run;
        while (i < line.length()) {
            if (line.charAt(i) != '`') {
                i++;
                continue;
            }
            int j = i;
            while (j < line.length() && line.charAt(j) == '`') {
                j++;
            }
            if (j - i == run) {
                return j;
            }
            i = j;
        }
        return -1;
    }

    /**
     * HTML 图片/链接标签与自动链接。
     */
    private static int htmlEnd(String line, int start) {
        int gt = line.indexOf('>', start + 1);
        if (gt < 0) {
            return -1;
        }
        String inner = line.substring(start + 1, gt);
        if (inner.isEmpty() || inner.indexOf('<') >= 0) {
            return -1;
        }
        int tagNameEnd = 1;
        while (tagNameEnd < inner.length() && Character.isLetterOrDigit(inner.charAt(tagNameEnd))) {
            tagNameEnd++;
        }
        if (tagNameEnd > 1 && tagNameEnd < inner.length()) {
            char boundary = inner.charAt(tagNameEnd);
            if (Character.isWhitespace(boundary) || boundary == '/') {
                String tag = inner.substring(0, tagNameEnd).toLowerCase(Locale.ROOT);
                if ("img".equals(tag)) {
                    return gt + 1;
                }
                if ("a".equals(tag)) {
                    int closeTag = indexOfIgnoreCase(line, "</a", gt);
                    if (closeTag < 0) {
                        return gt + 1;
                    }
                    int closeEnd = line.indexOf('>', closeTag);
                    return closeEnd < 0 ? gt + 1 : closeEnd + 1;
                }
            }
        }
        // 自动链接：<scheme:...> 或 <email@example.com>
        return AUTOLINK.matcher(inner).matches() ? gt + 1 : -1;
    }

    /**
     * 图片、链接与图片链接（[![alt](img)](url)）：从最外层 [ 开始解析，
     * 嵌套的图片语法自然包含在标签内，整体作为一个保护单元。
     */
    private int linkEnd(String line, int start) {
        int open = line.charAt(start) == '!' ? start + 1 : start;
        if (open >= line.length() || line.charAt(open) != '[') {
            return -1;
        }
        int labelEnd = bracketEnd(line, open);
        if (labelEnd < 0) {
            return -1;
        }
        int after = labelEnd + 1;
        if (after < line.length()) {
            char c = line.charAt(after);
            if (c == '(') {
                int close = parenEnd(line, after);
                if (close > 0) {
                    return close;
                }
            } else if (c == '[') {
                int refEnd = bracketEnd(line, after);
                if (refEnd > 0) {
                    return refEnd + 1;
                }
            }
        }
        // 简写引用 [label]：仅当文档中存在对应定义时才保护，避免误伤普通方括号文本
        String label = line.substring(open + 1, labelEnd);
        return definedLabels.contains(normalizeLabel(label)) ? labelEnd + 1 : -1;
    }

    private static int bracketEnd(String line, int open) {
        int depth = 0;
        for (int i = open; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\') {
                i++;
            } else if (c == '[') {
                depth++;
            } else if (c == ']' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private static int parenEnd(String line, int open) {
        int depth = 0;
        for (int i = open; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\') {
                i++;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }

    private static Set<String> referenceLabels(String content) {
        Set<String> labels = new HashSet<>();
        if (content == null || content.indexOf('[') < 0) {
            return labels;
        }
        Matcher matcher = REFERENCE_DEFINITION_SCAN.matcher(content);
        while (matcher.find()) {
            labels.add(normalizeLabel(matcher.group(1)));
        }
        return labels;
    }

    private static String normalizeLabel(String label) {
        return MarkdownPatterns.MULTIPLE_SPACES.matcher(label.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    private static int indexOfIgnoreCase(String text, String target, int from) {
        for (int i = Math.max(from, 0); i + target.length() <= text.length(); i++) {
            if (text.regionMatches(true, i, target, 0, target.length())) {
                return i;
            }
        }
        return -1;
    }
}
