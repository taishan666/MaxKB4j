package com.maxkb4j.knowledge.service.impl;

import com.maxkb4j.common.domain.dto.KeyAndValue;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.ParagraphSplit;
import com.maxkb4j.knowledge.dto.Split;
import com.maxkb4j.knowledge.service.IDocumentSplitApi;
import com.maxkb4j.knowledge.split.ChildChunkSplitter;
import com.maxkb4j.knowledge.split.HeadingTracker;
import com.maxkb4j.knowledge.split.MarkdownPatterns;
import com.maxkb4j.knowledge.split.MarkdownProtector;
import com.maxkb4j.knowledge.split.MarkdownTextCleaner;
import com.maxkb4j.knowledge.split.PatternTreeSplitter;
import com.maxkb4j.knowledge.split.TextSegment;
import com.maxkb4j.knowledge.util.SentenceSplitter;
import com.maxkb4j.knowledge.util.TextSplitter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 文档切分入口：按策略把文本切成段落，Markdown 原子块与行内语法在切分全程受保护。
 */
@Component
public class DocumentSplitServiceImpl implements IDocumentSplitApi {

    /** 智能分段：按标题逐级下钻。 */
    private static final String MODE_SMART = "smart";
    /** 高级分段：使用自定义分段标识。 */
    private static final String MODE_ADVANCED = "advanced";
    /** 高级分段的别名。 */
    private static final String MODE_CUSTOM = "custom";

    private static final int DEFAULT_LIMIT = 512;
    private static final int MIN_LIMIT = 50;
    private static final int MAX_LIMIT = 100000;

    /**
     * 相邻分块重叠比例（百分比）。重叠上限 = limit * overlapPercent / 100，
     * 缓解跨块边界信息丢失；设为 0 关闭重叠。
     */
    @Value("${knowledge.split.overlap-percent:10}")
    private int overlapPercent = 10;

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

    /**
     * 按切分策略切分文档：
     * <ul>
     *     <li>smart（默认，智能分段）：按标题逐级下钻建树，正文按句末标点分段；
     *     patterns 非空时覆盖默认的 h1~h6 标题层级。</li>
     *     <li>advanced/custom（高级分段）：按自定义分段标识逐层切分，超长片段再按句子切分。</li>
     * </ul>
     * 段落长度由 limit 控制；childLength 非空时把段落内容二次切分写入 {@link ParagraphSplit#getChunks()}。
     * 原子块（围栏代码块、引用块、表格）在两种模式下都整体保留为一个段落。
     */
    @Override
    public List<ParagraphSplit> split(String docText, Split split) {
        if (StringUtils.isBlank(docText)) {
            return Collections.emptyList();
        }
        String mode = resolveMode(split);
        String[] patterns = split == null || split.getPatterns() == null
                ? null
                : split.getPatterns().toArray(new String[0]);
        int limit = normalizeLimit(split == null ? null : split.getLimit(), DEFAULT_LIMIT);
        boolean autoClean = split != null && Boolean.TRUE.equals(split.getAutoClean());
        List<ParagraphSplit> paragraphs = MODE_SMART.equals(mode)
                ? PatternTreeSplitter.split(docText, patterns, limit, autoClean)
                : recursive(docText, patterns, limit, autoClean);
        return attachChunks(paragraphs, split == null ? null : split.getChildLength());
    }

    /**
     * 按 childLength 把段落内容二次切分写入 chunks；未配置 childLength 时不生成子块。
     */
    private static List<ParagraphSplit> attachChunks(List<ParagraphSplit> paragraphs, Integer childLength) {
        if (childLength == null) {
            return paragraphs;
        }
        int childLimit = Math.max(1, Math.min(MAX_LIMIT, childLength));
        for (ParagraphSplit paragraph : paragraphs) {
            paragraph.setChunks(ChildChunkSplitter.split(paragraph.getContent(), childLimit));
        }
        return paragraphs;
    }

    @Override
    public List<ParagraphSplit> smartSplit(String text) {
        if (StringUtils.isBlank(text)) {
            return Collections.emptyList();
        }
        MarkdownProtector protector = new MarkdownProtector(text);

        // 阶段1：按原子块与标题切分。标题状态跨块维护，代码块中的 # 不会被误判为标题
        HeadingTracker tracker = new HeadingTracker();
        List<ParagraphSplit> parts = new ArrayList<>();
        for (TextSegment segment : protector.protect(text)) {
            if (segment.atomic()) {
                if (StringUtils.isNotBlank(segment.content())) {
                    parts.add(ParagraphSplit.builder().title(tracker.currentTitle()).content(segment.content()).build());
                }
            } else {
                tracker.splitInto(parts, segment.content());
            }
        }

        // 阶段2：超长段落按句子切分
        // 阶段3：按原子块切分，块整体保留、非块文本清洗后按行合并
        List<ParagraphSplit> result = new ArrayList<>();
        for (ParagraphSplit part : parts) {
            if (StringUtils.isBlank(part.getContent())) {
                continue;
            }
            List<ParagraphSplit> splitParts = part.getContent().length() <= DEFAULT_LIMIT
                    ? Collections.singletonList(part)
                    : splitContentPreserveTable(part, DEFAULT_LIMIT, protector);
            for (ParagraphSplit splitPart : splitParts) {
                if (StringUtils.isNotBlank(splitPart.getContent())) {
                    result.addAll(splitPreservingBlocks(splitPart.getTitle(), splitPart.getContent(),
                            DEFAULT_LIMIT, protector));
                }
            }
        }
        protector.restore(result);
        return result;
    }

    /**
     * 按自定义 pattern 逐层切分，超长片段再按句子切分。
     */
    public List<ParagraphSplit> recursive(String docText, String[] patterns, int limit, Boolean autoClean) {
        if (StringUtils.isEmpty(docText)) {
            return Collections.emptyList();
        }

        // 编译自定义 patterns（非法正则抛业务异常）
        Pattern[] compiledPatterns = PatternTreeSplitter.compile(patterns);
        MarkdownProtector protector = new MarkdownProtector(docText);

        // 初始只有一个完整文本
        List<ParagraphSplit> parts = Collections.singletonList(
                ParagraphSplit.builder().title("").content(docText).build());
        // 按照标题层级循环切分；原子块跳过 pattern 切分，避免表格/代码/引用被切碎
        for (Pattern pattern : compiledPatterns) {
            if (pattern == null) {
                continue;
            }
            List<ParagraphSplit> titleParts = new ArrayList<>();
            for (ParagraphSplit part : parts) {
                for (TextSegment segment : protector.protect(part.getContent())) {
                    if (segment.atomic()) {
                        titleParts.add(ParagraphSplit.builder()
                                .title(part.getTitle()).content(segment.content()).build());
                    } else {
                        splitByPattern(titleParts, part.getTitle(), segment.content(), pattern);
                    }
                }
            }
            parts = titleParts;
        }
        // 所有 pattern 分割完成后，处理超长片段
        List<ParagraphSplit> result = new ArrayList<>();
        for (ParagraphSplit part : parts) {
            if (StringUtils.isNotBlank(part.getContent())) {
                // 内容已不超过 limit，无需再次切分
                if (part.getContent().length() <= limit) {
                    result.add(part);
                } else {
                    result.addAll(splitContentPreserveTable(part, limit, protector));
                }
            }
        }
        List<ParagraphSplit> paragraphs = new ArrayList<>();
        for (ParagraphSplit paragraph : result) {
            if (StringUtils.isBlank(paragraph.getContent())) {
                continue;
            }
            if (Boolean.TRUE.equals(autoClean)) {
                paragraph.setContent(MarkdownTextCleaner.cleanPreservingBlocks(paragraph.getContent()));
            }
            paragraphs.add(paragraph);
        }
        // 受保护内容还原放在清洗之后，保证图片/链接/代码语法不被清洗规则改动
        protector.restore(paragraphs);
        return paragraphs;
    }

    /**
     * 对超长内容切分，原子块整体保留为一个分段，
     * 非块文本按句子合并切分并回填 overlap 上下文。
     */
    public List<ParagraphSplit> splitContentPreserveTable(ParagraphSplit part, int limit) {
        MarkdownProtector protector = new MarkdownProtector(part.getContent());
        List<ParagraphSplit> result = splitContentPreserveTable(part, limit, protector);
        protector.restore(result);
        return result;
    }

    private List<ParagraphSplit> splitContentPreserveTable(ParagraphSplit part, int limit, MarkdownProtector protector) {
        String content = part.getContent();
        if (StringUtils.isBlank(content)) {
            return Collections.emptyList();
        }

        // 内容已不超过 limit，无需切分（避免调用昂贵的 SentenceSplitter）
        if (content.length() <= limit) {
            return Collections.singletonList(part);
        }

        List<ParagraphSplit> result = new ArrayList<>();
        for (TextSegment segment : protector.protect(content)) {
            if (segment.atomic()) {
                result.add(ParagraphSplit.builder().title(part.getTitle()).content(segment.content()).build());
                continue;
            }
            for (String text : SentenceSplitter.split(segment.content(), limit, overlapOf(limit))) {
                if (StringUtils.isNotBlank(text)) {
                    result.add(ParagraphSplit.builder().title(part.getTitle()).content(text.trim()).build());
                }
            }
        }
        return result;
    }

    /**
     * 按原子块切分：块整体保留为一个分段（不拆分、不清洗），非块文本清洗后按行合并。
     * 块不参与清洗，避免空行折叠把相邻两张表粘连成一张、代码缩进被压缩。
     */
    private static List<ParagraphSplit> splitPreservingBlocks(String title, String content, int limit,
                                                              MarkdownProtector protector) {
        List<ParagraphSplit> result = new ArrayList<>();
        for (TextSegment segment : protector.protect(content)) {
            if (segment.atomic()) {
                result.add(ParagraphSplit.builder().title(title).content(segment.content()).build());
                continue;
            }
            for (String line : lineSplit(MarkdownTextCleaner.clean(segment.content()), limit)) {
                if (StringUtils.isNotBlank(line)) {
                    result.add(ParagraphSplit.builder().title(title).content(line).build());
                }
            }
        }
        return result;
    }

    private static List<String> lineSplit(String text, int limit) {
        return TextSplitter.mergeChunksIntoParts(Arrays.asList(text.split("\n")), limit, "\n");
    }

    private static void splitByPattern(List<ParagraphSplit> target, String title, String content, Pattern pattern) {
        Matcher matcher = pattern.matcher(content);
        int lastEnd = 0;
        String lastTitle = title;
        while (matcher.find()) {
            String lastContent = content.substring(lastEnd, matcher.start()).trim();
            target.add(ParagraphSplit.builder().title(lastTitle).content(lastContent).build());
            String matched = matcher.group().trim();
            // 一级/二级标题作为新标题起点，不再拼接上级标题
            lastTitle = MarkdownPatterns.ROOT_HEADING.matcher(matched).matches()
                    ? " " + MarkdownTextCleaner.cleanTitle(matched)
                    : title + " " + MarkdownTextCleaner.cleanTitle(matched);
            lastEnd = matcher.end();
        }
        String endContent = content.substring(lastEnd).trim();
        if (!endContent.isEmpty()) {
            target.add(ParagraphSplit.builder().title(lastTitle).content(endContent).build());
        }
    }

    /**
     * 相邻分块的重叠字符数上限。
     */
    private int overlapOf(int limit) {
        return Math.max(0, limit * overlapPercent / 100);
    }

    /**
     * 归一化切分模式，未知模式显式报错而非静默按智能分段处理。
     */
    private static String resolveMode(Split split) {
        String mode = split == null || StringUtils.isBlank(split.getMode())
                ? MODE_SMART
                : split.getMode().trim().toLowerCase(Locale.ROOT);
        if (!MODE_SMART.equals(mode) && !MODE_ADVANCED.equals(mode) && !MODE_CUSTOM.equals(mode)) {
            throw new ApiException("knowledge.split.mode.unsupported", mode);
        }
        return mode;
    }

    private static int normalizeLimit(Integer value, int defaultLimit) {
        int limit = value == null ? defaultLimit : value;
        return Math.max(MIN_LIMIT, Math.min(MAX_LIMIT, limit));
    }
}
