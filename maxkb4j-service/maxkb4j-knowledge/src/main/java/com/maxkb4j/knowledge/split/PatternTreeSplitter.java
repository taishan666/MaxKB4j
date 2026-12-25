package com.maxkb4j.knowledge.split;

import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 对齐 MaxKB SplitModel 的切分器：按 pattern 层级建树，正文按句末标点智能分段，
 * 标题参与父级链路，超长标题的尾部回填到正文；limit 控制分段正文，childLength 控制最终段落。
 * 原子块（围栏代码块、引用块、表格）整体保留为一个段落，不清洗、不按长度切分。
 */
public final class PatternTreeSplitter {

    private static final int MAX_TITLE_LENGTH = 255;

    // 与 MaxKB TextSplitHandle 一致：未传 patterns 时按 h1~h6 标题层级切分
    private static final String[] DEFAULT_PATTERNS = {
            "(?<=^)# (?!-\\*- coding:).*|(?<=\\n)# (?!-\\*- coding:).*",
            "(?<=\\n)(?<!#)## (?!#).*|(?<=^)(?<!#)## (?!#).*",
            "(?<=\\n)(?<!#)### (?!#).*|(?<=^)(?<!#)### (?!#).*",
            "(?<=\\n)(?<!#)#### (?!#).*|(?<=^)(?<!#)#### (?!#).*",
            "(?<=\\n)(?<!#)##### (?!#).*|(?<=^)(?<!#)##### (?!#).*",
            "(?<=\\n)(?<!#)###### (?!#).*|(?<=^)(?<!#)###### (?!#).*"
    };

    private PatternTreeSplitter() {
    }

    /**
     * 编译自定义 pattern，非法正则抛业务异常。
     */
    public static Pattern[] compile(String[] patterns) {
        if (patterns == null) {
            return new Pattern[0];
        }
        Pattern[] compiled = new Pattern[patterns.length];
        for (int i = 0; i < patterns.length; i++) {
            if (patterns[i] != null && !patterns[i].trim().isEmpty()) {
                try {
                    compiled[i] = Pattern.compile(patterns[i]);
                } catch (PatternSyntaxException e) {
                    throw new ApiException("knowledge.split.pattern.invalid", patterns[i]);
                }
            }
        }
        return compiled;
    }

    /**
     * patterns 为空时按标题层级切分。
     */
    public static List<ParagraphSimple> split(String text, String[] patterns,
                                             int sectionLimit, int childLimit, boolean autoClean) {
        if (StringUtils.isBlank(text)) {
            return Collections.emptyList();
        }
        String[] effectivePatterns = patterns != null && patterns.length > 0 ? patterns : DEFAULT_PATTERNS;
        return split(MarkdownTextCleaner.normalize(text), compile(effectivePatterns), sectionLimit, childLimit, autoClean);
    }

    private static List<ParagraphSimple> split(String text, Pattern[] patterns,
                                               int sectionLimit, int childLimit, boolean autoClean) {
        MarkdownProtector protector = new MarkdownProtector(text);

        List<Section> sections = new ArrayList<>();
        List<String> currentTitles = new ArrayList<>();
        for (TextSegment segment : protector.protect(text)) {
            if (segment.atomic()) {
                sections.add(Section.block(new ArrayList<>(currentTitles), segment.content()));
                continue;
            }
            for (Section section : parseTree(segment.content(), patterns, 0, currentTitles)) {
                sections.add(section);
                currentTitles = new ArrayList<>(section.titles());
            }
        }

        Set<String> allTitles = new HashSet<>();
        for (Section section : sections) {
            String title = section.title();
            if (StringUtils.isNotBlank(title)) {
                allTitles.add(title);
            }
        }

        List<ParagraphSimple> result = new ArrayList<>();
        for (Section section : sections) {
            String title = section.title();
            String content = section.content();
            if (section.atomic()) {
                if (StringUtils.isNotBlank(content)) {
                    result.add(ParagraphSimple.builder().title(title).content(content.trim()).build());
                }
                continue;
            }
            if (autoClean) {
                content = MarkdownTextCleaner.filterSpecialChars(content);
            }
            if (StringUtils.isBlank(content) && StringUtils.isNotBlank(title)) {
                String originalTitle = title;
                boolean childTitleExists = false;
                for (String candidate : allTitles) {
                    if (!candidate.equals(originalTitle) && candidate.contains(originalTitle)) {
                        childTitleExists = true;
                        break;
                    }
                }
                title = "";
                content = childTitleExists ? "" : originalTitle;
            }
            if (title.length() > MAX_TITLE_LENGTH) {
                String tail = title.substring(MAX_TITLE_LENGTH);
                title = title.substring(0, MAX_TITLE_LENGTH);
                content = tail + content;
            }
            for (String part : smartSplitParagraph(content, sectionLimit, false)) {
                if (autoClean) {
                    part = MarkdownTextCleaner.filterSpecialChars(part);
                }
                for (String chunk : smartSplitParagraph(part, childLimit, true)) {
                    if (StringUtils.isNotBlank(chunk)) {
                        result.add(ParagraphSimple.builder().title(title).content(chunk.trim()).build());
                    }
                }
            }
        }
        protector.restore(result);
        return result;
    }

    /**
     * 在 limit 之前寻找最近的句末标点或换行，分隔符保留在当前段。
     */
    private static List<String> smartSplitParagraph(String content, int limit, boolean keepWhitespace) {
        List<String> result = new ArrayList<>();
        if (StringUtils.isEmpty(content)) {
            return result;
        }
        int length = content.length();
        int start = 0;
        while (start < length) {
            int end = start + limit;
            if (end >= length) {
                result.add(content.substring(start));
                break;
            }
            int bestSplit = end;
            int lower = start + limit / 2;
            for (int pos = end; pos > lower; pos--) {
                char c = content.charAt(pos - 1);
                if (c == '。' || c == '.' || c == '！' || c == '!' || c == '？' || c == '?' || c == '\n') {
                    bestSplit = pos;
                    break;
                }
            }
            result.add(content.substring(start, bestSplit));
            start = bestSplit;
        }
        if (keepWhitespace) {
            return result;
        }
        List<String> nonBlank = new ArrayList<>();
        for (String text : result) {
            if (StringUtils.isNotBlank(text)) {
                nonBlank.add(text);
            }
        }
        return nonBlank;
    }

    private static List<TitleMatch> findTitles(String text, Pattern[] patterns, int index) {
        for (int i = index; i < patterns.length; i++) {
            Pattern pattern = patterns[i];
            if (pattern == null) {
                continue;
            }
            List<TitleMatch> matches = collectTitleMatches(text, pattern);
            if (!matches.isEmpty()) {
                matches.sort(Comparator.comparingInt(TitleMatch::start));
                return matches;
            }
        }
        return Collections.emptyList();
    }

    private static List<TitleMatch> collectTitleMatches(String text, Pattern pattern) {
        List<TitleMatch> result = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            int groupCount = matcher.groupCount();
            if (groupCount == 0) {
                addTitleMatch(result, matcher, 0);
            } else {
                for (int group = 1; group <= groupCount; group++) {
                    addTitleMatch(result, matcher, group);
                }
            }
        }
        return result;
    }

    private static void addTitleMatch(List<TitleMatch> target, Matcher matcher, int group) {
        String value = matcher.group(group);
        if (value == null) {
            return;
        }
        String content = value.length() > MAX_TITLE_LENGTH ? value.substring(0, MAX_TITLE_LENGTH) : value;
        if (content.trim().isEmpty() || content.replace("#", "").trim().isEmpty()) {
            return;
        }
        target.add(new TitleMatch(matcher.start(group), content));
    }

    /**
     * 递归解析标题层级：当前层使用第一个命中文本的 pattern，子层从下一个 pattern 继续。
     */
    private static List<Section> parseTree(String text, Pattern[] patterns, int index, List<String> parentTitles) {
        if (StringUtils.isEmpty(text)) {
            return Collections.singletonList(Section.text(new ArrayList<>(parentTitles), ""));
        }
        List<TitleMatch> titles = findTitles(text, patterns, index);
        if (titles.isEmpty()) {
            return Collections.singletonList(Section.text(new ArrayList<>(parentTitles), text));
        }
        List<Section> result = new ArrayList<>();
        int cursor = 0;
        for (int i = 0; i < titles.size(); i++) {
            TitleMatch title = titles.get(i);
            if (cursor < title.start()) {
                result.add(Section.text(new ArrayList<>(parentTitles), text.substring(cursor, title.start())));
            }
            String cleaned = MarkdownTextCleaner.cleanTitleLikePython(title.text());
            List<String> childTitles = new ArrayList<>();
            // 一级/二级标题作为新起点，不再拼接上级标题
            if (MarkdownPatterns.ROOT_HEADING.matcher(title.text().trim()).matches()) {
                childTitles.add(cleaned);
            } else {
                childTitles.addAll(parentTitles);
                childTitles.add(cleaned);
            }
            int bodyStart = Math.min(text.length(), title.start() + title.text().length());
            int bodyEnd = i + 1 < titles.size() ? titles.get(i + 1).start() : text.length();
            if (bodyEnd < bodyStart) {
                bodyEnd = bodyStart;
            }
            result.addAll(parseTree(text.substring(bodyStart, bodyEnd), patterns, index + 1, childTitles));
            cursor = bodyEnd;
        }
        if (cursor < text.length()) {
            result.add(Section.text(new ArrayList<>(parentTitles), text.substring(cursor)));
        }
        return result;
    }

    private record TitleMatch(int start, String text) {
    }

    private record Section(List<String> titles, String content, boolean atomic) {

        static Section text(List<String> titles, String content) {
            return new Section(titles, content, false);
        }

        static Section block(List<String> titles, String content) {
            return new Section(titles, content, true);
        }

        String title() {
            return String.join(" ", titles);
        }
    }
}
