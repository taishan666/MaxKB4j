package com.maxkb4j.knowledge.split;

import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 按长度切分段落：优先在 limit 之前的句末标点或换行处断开，分隔符保留在当前段。
 */
public final class ParagraphSplitter {

    private ParagraphSplitter() {
    }

    /**
     * @param keepWhitespace 是否保留纯空白片段
     */
    public static List<String> split(String content, int limit, boolean keepWhitespace) {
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
}
