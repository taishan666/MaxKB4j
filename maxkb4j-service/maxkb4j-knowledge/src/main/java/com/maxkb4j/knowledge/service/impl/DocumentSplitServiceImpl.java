package com.maxkb4j.knowledge.service.impl;

import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.service.IDocumentSplitService;
import com.maxkb4j.knowledge.util.SentenceSplitter;
import com.maxkb4j.knowledge.util.TextSplitter;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Component
public class DocumentSplitServiceImpl implements IDocumentSplitService {

    // 预编译正则表达式以提高性能
    private static final Pattern MULTIPLE_SPACES = Pattern.compile(" +");
    private static final Pattern MULTIPLE_NEWLINES = Pattern.compile("\n{2,}");
    // 统一移除 Markdown 标题前缀（仅匹配行首 1~6 个 # 后跟空格，
    // 避免破坏表格单元格、图片 alt/URL 中出现的 "# "）
    private static final Pattern MARKDOWN_HEADER = Pattern.compile("(?m)^#{1,6} +");

    // 原子块标记：代码块/引用块/表格在切分与清洗过程中整体传递
    private static final String BLOCK_OPEN = "{{BLOCK:";
    private static final String BLOCK_CLOSE = "{{/BLOCK}}";
    private static final String BLOCK_CODE = "CODE";
    private static final String BLOCK_QUOTE = "QUOTE";
    private static final String BLOCK_TABLE = "TABLE";

    // GFM 表格分隔行：单元格为 -、:---、---:、:---:，至少含一个 |
    private static final Pattern TABLE_DELIMITER = Pattern.compile("\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?");
    // 围栏代码块起始行：最多 3 个空格缩进 + 至少 3 个 ` 或 ~
    private static final Pattern FENCE_OPEN = Pattern.compile("^ {0,3}(`{3,}|~{3,}).*$");
    // 引用块行：最多 3 个空格缩进 + >
    private static final Pattern QUOTE_LINE = Pattern.compile("^ {0,3}>.*$");
    // 引用式链接/图片定义行：[label]: dest "title"
    private static final String REFERENCE_DEFINITION_REGEX =
            " {0,3}\\[([^\\]\\n]+)\\]:[ \\t]*(?:<[^>\\n]*>|[^\\s<>\\n]+)(?:[ \\t]+(?:\"[^\"\\n]*\"|'[^'\\n]*'|\\([^)\\n]*\\)))?[ \\t]*";
    private static final Pattern REFERENCE_DEFINITION_LINE = Pattern.compile("^" + REFERENCE_DEFINITION_REGEX + "$");
    private static final Pattern REFERENCE_DEFINITION_SCAN =
            Pattern.compile("^" + REFERENCE_DEFINITION_REGEX + "$", Pattern.MULTILINE);
    // 自动链接 <scheme:...> 与 <email@example.com>
    private static final Pattern AUTOLINK =
            Pattern.compile("[A-Za-z][A-Za-z0-9+.\\-]*:[^\\s<>]*|[^\\s<>@]+@[^\\s<>@]+\\.[^\\s<>@]+");

    // 统一标题正则：一次匹配所有 h1~h6 标题，替代原来 6 次扫描
    private static final Pattern UNIFIED_HEADING_PATTERN = Pattern.compile("(?m)^((#{1,6})\\s+(.+))$");

    // 行内受保护内容（图片/链接/图片链接/引用/行内代码/HTML 标签）占位符
    private static final String PLACEHOLDER_PREFIX = "{{MD_";
    private static final String PLACEHOLDER_SUFFIX = "}}";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{MD_\\d+_\\d+}}");
    // 每次掩码使用独立序号，避免内外层嵌套掩码时占位符互相覆盖
    private static final AtomicLong MASK_SEQ = new AtomicLong();

    private static final int DEFAULT_LIMIT = 512;

    // PDF 跨页提取的表格中间可能夹杂空行、页脚或单元格折行，容忍的连续非表格行数
    private static final int TABLE_GAP_TOLERANCE = 3;

    /**
     * 相邻分块重叠比例（百分比）。重叠上限 = limit * overlapPercent / 100，
     * 缓解跨块边界信息丢失；设为 0 关闭重叠。
     */
    @Value("${knowledge.split.overlap-percent:10}")
    private int overlapPercent = 10;

    private static String buildTitleFromStack(String[] headingStack) {
        // 格式与原 recursive 一致："" + " " + heading → " Introduction Background"
        StringBuilder sb = new StringBuilder();
        for (String h : headingStack) {
            if (h != null) {
                sb.append(" ").append(h);
            }
        }
        return sb.toString();
    }

    public static List<String> lineSplit(String text, int limit) {
        String[] texts = text.split("\n");
        return TextSplitter.mergeChunksIntoParts(Arrays.asList(texts), limit, "\n");
    }

    /**
     * 清理字符串中的多余空格和空行，并移除 Markdown 标题符号
     */
    public static String cleanAndFilter(String input) {
        if (StringUtils.isEmpty(input)) {
            return "";
        }
        String result = MULTIPLE_SPACES.matcher(input).replaceAll(" ");
        result = MULTIPLE_NEWLINES.matcher(result).replaceAll("\n");
        result = MARKDOWN_HEADER.matcher(result).replaceAll("");
        return result.trim();
    }

    private static String cleanTitle(String input) {
        String result = MARKDOWN_HEADER.matcher(input).replaceAll("");
        return result.trim();
    }

    // ==================== 受保护内容掩码 ====================

    /**
     * 记录被替换的原始片段，切分/清洗完成后原样还原。
     * 占位符不含空格、换行与中英文标点，自定义 pattern 与句子切分都不会从中间切断。
     */
    private static final class Mask {

        private final long id = MASK_SEQ.incrementAndGet();
        private final Map<String, String> values = new LinkedHashMap<>();

        String put(String original) {
            String placeholder = PLACEHOLDER_PREFIX + id + "_" + values.size() + PLACEHOLDER_SUFFIX;
            values.put(placeholder, original);
            return placeholder;
        }

        boolean isEmpty() {
            return values.isEmpty();
        }

        String restore(String text) {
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
    }

    private static void restoreAll(List<ParagraphSimple> paragraphs, Mask mask) {
        if (mask.isEmpty()) {
            return;
        }
        for (ParagraphSimple paragraph : paragraphs) {
            paragraph.setTitle(mask.restore(paragraph.getTitle()));
            paragraph.setContent(mask.restore(paragraph.getContent()));
        }
    }

    /**
     * 把内容拆成「原子块 + 普通文本」：代码块、引用块、表格整体保留为块，
     * 普通文本中的图片/链接/图片链接/引用/行内代码替换为占位符。
     */
    private static List<String> protectedSegments(String content, Mask mask, Set<String> definedLabels) {
        List<String> segments = new ArrayList<>();
        for (String segment : splitIntoBlocks(content)) {
            segments.add(isBlockSegment(segment) ? segment : maskInline(segment, mask, definedLabels));
        }
        return segments;
    }

    /**
     * 逐行替换行内受保护内容。所有行内语法都不跨行，因此按行处理可避免
     * 代码块中未配对的反引号与块外内容配对而吞掉大段文本。
     */
    private static String maskInline(String text, Mask mask, Set<String> definedLabels) {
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
            sb.append(maskLine(lines[i], mask, definedLabels));
        }
        return sb.toString();
    }

    private static String maskLine(String line, Mask mask, Set<String> definedLabels) {
        // 引用定义整行保护，避免定义被切开或被清洗规则改动
        if (line.indexOf('[') >= 0 && REFERENCE_DEFINITION_LINE.matcher(line).matches()) {
            return mask.put(line);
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
            int end = protectedEnd(line, start, definedLabels);
            if (end < 0) {
                search = next + 1;
                continue;
            }
            sb.append(line, cursor, start);
            sb.append(mask.put(line.substring(start, end)));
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
    private static int protectedEnd(String line, int start, Set<String> definedLabels) {
        char c = line.charAt(start);
        if (c == '`') {
            return codeSpanEnd(line, start);
        }
        if (c == '<') {
            return htmlEnd(line, start);
        }
        return linkEnd(line, start, definedLabels);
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
    private static int linkEnd(String line, int start, Set<String> definedLabels) {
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
        return MULTIPLE_SPACES.matcher(label.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    private static int indexOfIgnoreCase(String text, String target, int from) {
        for (int i = Math.max(from, 0); i + target.length() <= text.length(); i++) {
            if (text.regionMatches(true, i, target, 0, target.length())) {
                return i;
            }
        }
        return -1;
    }

    // ==================== 原子块识别 ====================

    private static boolean isBlockSegment(String segment) {
        return segment.startsWith(BLOCK_OPEN) && segment.endsWith(BLOCK_CLOSE);
    }

    private static String unwrapBlock(String segment) {
        int contentStart = segment.indexOf("}}") + 2;
        return segment.substring(contentStart, segment.length() - BLOCK_CLOSE.length());
    }

    private static String wrapBlock(String type, String[] lines, int from, int to) {
        StringBuilder sb = new StringBuilder(BLOCK_OPEN).append(type).append("}}");
        for (int j = from; j < to; j++) {
            sb.append(lines[j]).append("\n");
        }
        return sb.append(BLOCK_CLOSE).toString();
    }

    private static boolean isTableDelimiter(String trimmedLine) {
        return trimmedLine.contains("|") && TABLE_DELIMITER.matcher(trimmedLine).matches();
    }

    /**
     * 返回从 start 开始的表格块结束下标（不含），不是表格时返回 start。
     * 判定：以 | 开头的行（原有行为），或第 2 行为 GFM 分隔行的无前导管道表格。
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

    /**
     * 将文本按原子块（代码块/引用块/表格）与普通文本分段。用逐行检测替代原正则匹配，
     * 避免 (?sm).*? 惰性匹配在大文本上的回溯开销。
     */
    private static @NotNull List<String> splitIntoBlocks(String content) {
        if (content == null || content.isEmpty()) {
            return Collections.singletonList(content);
        }
        // 快速检查：不含块级标记时一定没有原子块
        if (content.indexOf('|') < 0 && content.indexOf('`') < 0
                && content.indexOf('~') < 0 && content.indexOf('>') < 0) {
            return Collections.singletonList(content);
        }

        String[] lines = content.split("\n");
        List<String> segments = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        int i = 0;
        while (i < lines.length) {
            int blockEnd = codeFenceEnd(lines, i);
            String type = BLOCK_CODE;
            if (blockEnd <= i) {
                blockEnd = quoteBlockEnd(lines, i);
                type = BLOCK_QUOTE;
            }
            if (blockEnd <= i) {
                blockEnd = tableBlockEnd(lines, i);
                type = BLOCK_TABLE;
            }
            if (blockEnd > i) {
                if (!buffer.isEmpty()) {
                    segments.add(buffer.toString());
                    buffer = new StringBuilder();
                }
                segments.add(wrapBlock(type, lines, i, blockEnd));
                i = blockEnd;
            } else {
                buffer.append(lines[i]).append("\n");
                i++;
            }
        }

        // 处理尾部缓冲
        if (!buffer.isEmpty()) {
            segments.add(buffer.toString());
        }

        return segments;
    }

    /**
     * 清洗文本但跳过原子块，避免代码缩进与引用结构被空格/空行折叠破坏。
     */
    private static String cleanPreservingBlocks(String content) {
        if (StringUtils.isEmpty(content)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String segment : splitIntoBlocks(content)) {
            String piece = isBlockSegment(segment) ? unwrapBlock(segment) : cleanAndFilter(segment);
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

    // ==================== 切分入口 ====================

    /**
     * 对超长内容切分，原子块整体保留为一个分段，
     * 非块文本按句子合并切分并回填 overlap 上下文。
     */
    public List<ParagraphSimple> splitContentPreserveTable(ParagraphSimple part, int limit) {
        String content = part.getContent();

        if (StringUtils.isBlank(content)) {
            return Collections.emptyList();
        }

        // 内容已不超过 limit，无需切分（避免调用昂贵的 SentenceSplitter）
        if (content.length() <= limit) {
            return Collections.singletonList(part);
        }

        Mask mask = new Mask();
        List<String> segments = protectedSegments(content, mask, referenceLabels(content));

        // 遍历 segments，对非块段切分，块段整体保留
        List<ParagraphSimple> result = new ArrayList<>();
        for (String seg : segments) {
            if (isBlockSegment(seg)) {
                result.add(ParagraphSimple.builder()
                        .title(part.getTitle())
                        .content(unwrapBlock(seg))
                        .build());
            } else {
                List<String> texts = SentenceSplitter.split(seg, limit, overlapOf(limit));
                for (String text : texts) {
                    if (StringUtils.isNotBlank(text)) {
                        result.add(ParagraphSimple.builder()
                                .title(part.getTitle())
                                .content(text.trim())
                                .build());
                    }
                }
            }
        }

        restoreAll(result, mask);
        return result;
    }

    /**
     * 相邻分块的重叠字符数上限。
     */
    private int overlapOf(int limit) {
        return Math.max(0, limit * overlapPercent / 100);
    }

    public List<ParagraphSimple> split(String docText, String[] patterns, Integer limit, Boolean withFilter) {
        if (patterns != null && patterns.length > 0) {
            // limit 未传时使用 DEFAULT_LIMIT，避免 Integer→int 拆箱 NPE
            return recursive(docText, patterns, limit != null ? limit : DEFAULT_LIMIT, withFilter);
        } else {
            return smartSplit(docText);
        }
    }

    public List<ParagraphSimple> smartSplit(String text) {
        Mask mask = new Mask();
        Set<String> definedLabels = referenceLabels(text);

        // 阶段1：按原子块与标题切分。标题状态跨块维护，代码块中的 # 不会被误判为标题
        HeadingTracker tracker = new HeadingTracker();
        List<ParagraphSimple> parts = new ArrayList<>();
        for (String segment : splitIntoBlocks(text)) {
            if (isBlockSegment(segment)) {
                String content = unwrapBlock(segment);
                if (StringUtils.isNotBlank(content)) {
                    parts.add(ParagraphSimple.builder().title(tracker.currentTitle()).content(content).build());
                }
            } else {
                tracker.splitInto(parts, maskInline(segment, mask, definedLabels));
            }
        }

        // 阶段2：超长段落走 splitContentPreserveTable（与原 recursive 行为一致）
        // 阶段3：按原子块切分，块整体保留、非块文本清洗后按行合并
        List<ParagraphSimple> result = new ArrayList<>();
        for (ParagraphSimple part : parts) {
            if (StringUtils.isBlank(part.getContent())) {
                continue;
            }
            List<ParagraphSimple> splitParts = part.getContent().length() <= DEFAULT_LIMIT
                    ? Collections.singletonList(part)
                    : splitContentPreserveTable(part, DEFAULT_LIMIT);
            for (ParagraphSimple splitPart : splitParts) {
                if (StringUtils.isNotBlank(splitPart.getContent())) {
                    result.addAll(splitPreservingBlocks(splitPart.getTitle(), splitPart.getContent(), DEFAULT_LIMIT));
                }
            }
        }
        restoreAll(result, mask);
        return result;
    }

    /**
     * 按原子块切分：块整体保留为一个分段（不拆分、不清洗），非块文本清洗后按行合并。
     * 块不做 cleanAndFilter，避免空行折叠把相邻两张表粘连成一张、代码缩进被压缩；
     * 行内受保护内容先替换为占位符，避免清洗规则与行切分改动其语法。
     */
    private static List<ParagraphSimple> splitPreservingBlocks(String title, String content, int limit) {
        Mask mask = new Mask();
        List<ParagraphSimple> result = new ArrayList<>();
        for (String seg : protectedSegments(content, mask, referenceLabels(content))) {
            if (isBlockSegment(seg)) {
                result.add(ParagraphSimple.builder().title(title).content(unwrapBlock(seg)).build());
                continue;
            }
            for (String line : lineSplit(cleanAndFilter(seg), limit)) {
                if (StringUtils.isNotBlank(line)) {
                    result.add(ParagraphSimple.builder().title(title).content(line).build());
                }
            }
        }
        restoreAll(result, mask);
        return result;
    }

    /**
     * 维护 h1~h6 标题层级栈，单次正则扫描按标题切分文本段。
     */
    private static final class HeadingTracker {

        private final String[] stack = new String[6];
        private String title = "";

        String currentTitle() {
            return title;
        }

        void splitInto(List<ParagraphSimple> target, String text) {
            Matcher matcher = UNIFIED_HEADING_PATTERN.matcher(text);
            int lastEnd = 0;
            while (matcher.find()) {
                // 本标题之前的内容
                String contentBefore = text.substring(lastEnd, matcher.start()).trim();
                if (!contentBefore.isEmpty()) {
                    target.add(ParagraphSimple.builder().title(title).content(contentBefore).build());
                }

                // 更新标题层级栈
                int level = matcher.group(2).length(); // # 的个数
                stack[level - 1] = matcher.group(3).trim();
                // 低层级标题清空
                for (int i = level; i < 6; i++) {
                    stack[i] = null;
                }
                title = buildTitleFromStack(stack);

                lastEnd = matcher.end();
            }

            // 最后一段内容
            String endContent = text.substring(lastEnd).trim();
            if (!endContent.isEmpty()) {
                target.add(ParagraphSimple.builder().title(title).content(endContent).build());
            }
        }
    }

    public List<ParagraphSimple> recursive(String docText, String[] patterns, int limit, Boolean withFilter) {
        if (docText == null || docText.isEmpty()) {
            return Collections.emptyList();
        }

        // 编译自定义 patterns（非法正则抛业务异常）
        Pattern[] compiledPatterns = new Pattern[patterns.length];
        for (int i = 0; i < patterns.length; i++) {
            if (patterns[i] != null && !patterns[i].isEmpty()) {
                try {
                    compiledPatterns[i] = Pattern.compile(patterns[i]);
                } catch (PatternSyntaxException e) {
                    throw new ApiException("knowledge.split.pattern.invalid", patterns[i]);
                }
            }
        }

        Mask mask = new Mask();
        Set<String> definedLabels = referenceLabels(docText);

        // 初始只有一个完整文本
        List<ParagraphSimple> parts = Collections.singletonList(ParagraphSimple.builder().title("").content(docText).build());
        // 按照标题层级循环切分；原子块跳过 pattern 切分，避免表格/代码/引用被切碎
        for (Pattern pattern : compiledPatterns) {
            if (pattern == null) continue;
            List<ParagraphSimple> titleParts = new ArrayList<>();
            for (ParagraphSimple part : parts) {
                for (String segment : protectedSegments(part.getContent(), mask, definedLabels)) {
                    if (isBlockSegment(segment)) {
                        titleParts.add(ParagraphSimple.builder().title(part.getTitle()).content(unwrapBlock(segment)).build());
                    } else {
                        splitByPattern(titleParts, part.getTitle(), segment, pattern);
                    }
                }
            }
            parts = titleParts;
        }
        // 所有 pattern 分割完成后，处理超长片段
        List<ParagraphSimple> result = new ArrayList<>();
        for (ParagraphSimple part : parts) {
            if (StringUtils.isNotBlank(part.getContent())) {
                // 内容已不超过 limit，无需再次切分
                if (part.getContent().length() <= limit) {
                    result.add(part);
                } else {
                    List<ParagraphSimple> splitParts = splitContentPreserveTable(part, limit);
                    result.addAll(splitParts);
                }
            }
        }
        List<ParagraphSimple> paragraphs = new ArrayList<>();
        for (ParagraphSimple paragraph : result) {
            if (StringUtils.isBlank(paragraph.getContent())) {
                continue;
            }
            if (Boolean.TRUE.equals(withFilter)) {
                paragraph.setContent(cleanPreservingBlocks(paragraph.getContent()));
            }
            paragraphs.add(paragraph);
        }
        // 受保护内容还原放在清洗之后，保证图片/链接/代码语法不被清洗规则改动
        restoreAll(paragraphs, mask);
        return paragraphs;
    }

    private static void splitByPattern(List<ParagraphSimple> target, String title, String content, Pattern pattern) {
        Matcher matcher = pattern.matcher(content);
        int lastEnd = 0;
        String lastTitle = title;
        while (matcher.find()) {
            String lastContent = content.substring(lastEnd, matcher.start()).trim();
            target.add(ParagraphSimple.builder().title(lastTitle).content(lastContent).build());
            lastTitle = title + " " + cleanTitle(matcher.group());
            lastEnd = matcher.end();
        }
        String endContent = content.substring(lastEnd).trim();
        if (!endContent.isEmpty()) {
            target.add(ParagraphSimple.builder().title(lastTitle).content(endContent).build());
        }
    }

    public List<KeyAndValue> splitPattern() {
        return Arrays.asList(
                new KeyAndValue("#", "(?<=^)# .*|(?<=\\n)# .*"),
                new KeyAndValue("##", "(?<=\\n)(?<!#)## (?!#).*|(?<=^)(?<!#)## (?!#).*"),
                new KeyAndValue("###", "(?<=\\n)(?<!#)### (?!#).*|(?<=^)(?<!#)### (?!#).*"),
                new KeyAndValue("####", "(?<=\\n)(?<!#)#### (?!#).*|(?<=^)(?<!#)#### (?!#).*"),
                new KeyAndValue("#####", "(?<=\\n)(?<!#)##### (?!#).*|(?<=^)(?<!#)##### (?!#).*"),
                new KeyAndValue("######", "(?<=\\n)(?<!#)###### (?!#).*|(?<=^)(?<!#)###### (?!#).*"),
                new KeyAndValue("-", "(?<! )- .*"),
                new KeyAndValue("space", "(?<! ) (?! )"),
                new KeyAndValue("semicolon", "(?<!；)；(?!；)"),
                new KeyAndValue("comma", "(?<!，)，(?!，)"),
                new KeyAndValue("period", "(?<!。)。(?!。)"),
                new KeyAndValue("enter", "(?<!\\n)\\n(?!\\n)"),
                new KeyAndValue("blank line", "(?<!\\n)\\n\\n(?!\\n)")
        );
    }
}
