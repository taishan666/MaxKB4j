package com.maxkb4j.workflow.message;

/**
 * 输出内容块类型，对应 Python 版 {@code content_type.ContentType}。
 */
public enum ContentType {

    TEXT,
    HTML,
    FILE,
    ECHARTS,
    REASONING,
    FAILURE,
    TOOL,
    CONTINUE,
    BREAK,
    FORM,
    PROGRESS,
    USAGE
}
