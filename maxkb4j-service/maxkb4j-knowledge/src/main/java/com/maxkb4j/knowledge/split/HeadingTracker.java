package com.maxkb4j.knowledge.split;

import com.maxkb4j.knowledge.dto.ParagraphSimple;

import java.util.List;
import java.util.regex.Matcher;

/**
 * 维护 h1~h6 标题层级栈，单次正则扫描按标题切分文本段。
 */
public final class HeadingTracker {

    private final String[] stack = new String[6];
    private String title = "";

    public String currentTitle() {
        return title;
    }

    public void splitInto(List<ParagraphSimple> target, String text) {
        Matcher matcher = MarkdownPatterns.UNIFIED_HEADING.matcher(text);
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
            title = buildTitle(stack);

            lastEnd = matcher.end();
        }

        // 最后一段内容
        String endContent = text.substring(lastEnd).trim();
        if (!endContent.isEmpty()) {
            target.add(ParagraphSimple.builder().title(title).content(endContent).build());
        }
    }

    private static String buildTitle(String[] headingStack) {
        // 一级标题不与二级标题拼接：存在二级及以上标题时，从二级开始生成标题
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < headingStack.length; i++) {
            String h = headingStack[i];
            if (h != null) {
                sb.append(" ").append(h);
            }
        }
        if (sb.isEmpty() && headingStack[0] != null) {
            sb.append(" ").append(headingStack[0]);
        }
        return sb.toString();
    }
}
