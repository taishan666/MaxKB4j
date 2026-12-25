package com.maxkb4j.knowledge.service.impl;

import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.dto.ParagraphSplit;
import com.maxkb4j.knowledge.dto.Split;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 分段时 Markdown 表格与图片的原子性测试：表格行不脱离表头、图片语法不被切断。
 */
class DocumentSplitServiceImplTest {

    private final DocumentSplitServiceImpl service = new DocumentSplitServiceImpl();

    @Test
    void smartSplit_keepsTableWhole() {
        StringBuilder text = new StringBuilder("| 名称 | 说明 |\n| --- | --- |\n");
        for (int i = 0; i < 20; i++) {
            text.append("| 参数").append(i).append(" | 描述").append(i).append(" |\n");
        }

        List<ParagraphSplit> slices = tableSlices(service.smartSplit(text.toString()));

        assertEquals(1, slices.size(), "表格应整体保留在一个分段");
        assertTrue(slices.get(0).getContent().contains("| 参数19 | 描述19 |"));
    }

    @Test
    void smartSplit_keepsOversizedTableWholeInSingleParagraph() {
        StringBuilder text = new StringBuilder("| 名称 | 说明 |\n| --- | --- |\n");
        for (int i = 0; i < 120; i++) {
            text.append("| 参数").append(i).append(" | 描述说明文字").append(i).append(" |\n");
        }

        List<ParagraphSplit> slices = tableSlices(service.smartSplit(text.toString()));

        assertEquals(1, slices.size(), "超长表格也不拆分，应完整放入一个分段");
        String content = slices.get(0).getContent();
        assertTrue(content.startsWith("| 名称 | 说明 |"));
        assertTrue(content.contains("| --- | --- |"));
        assertTrue(content.contains("| 参数0 | 描述说明文字0 |"));
        assertTrue(content.contains("| 参数119 | 描述说明文字119 |"));
    }

    private static List<ParagraphSplit> tableSlices(List<ParagraphSplit> paragraphs) {
        return paragraphs.stream().filter(p -> p.getContent().contains("| 参数")).toList();
    }

    @Test
    void smartSplit_keepsPageBrokenTableWhole() {
        StringBuilder text = new StringBuilder("| 名称 | 说明 |\n| --- | --- |\n");
        for (int i = 0; i < 10; i++) {
            text.append("| 参数").append(i).append(" | 描述").append(i).append(" |\n");
        }
        // PDF 跨页提取：空行 + 页脚 + 单元格折行
        text.append("\n第 3 页\n单元格折行内容\n");
        for (int i = 10; i < 20; i++) {
            text.append("| 参数").append(i).append(" | 描述").append(i).append(" |\n");
        }
        text.append("\n后续文字。".repeat(80));

        List<ParagraphSplit> slices = tableSlices(service.smartSplit(text.toString()));

        assertEquals(1, slices.size(), "跨页表格应完整放入一个分段");
        String content = slices.get(0).getContent();
        assertTrue(content.contains("| 参数0 | 描述0 |"));
        assertTrue(content.contains("| 参数19 | 描述19 |"));
    }

    @Test
    void smartSplit_keepsLeadingPipeTableRowsWithHeader() {
        StringBuilder text = new StringBuilder("前置说明文字。".repeat(80)).append("\n\n");
        text.append("| 名称 | 说明 |\n| --- | --- |\n");
        for (int i = 0; i < 30; i++) {
            text.append("| 参数").append(i).append(" | 描述").append(i).append(" |\n");
        }
        text.append("\n后续文字。".repeat(80));

        List<ParagraphSplit> paragraphs = service.smartSplit(text.toString());

        String all = join(paragraphs);
        assertTrue(all.contains("| 参数0 | 描述0 |"));
        assertTrue(all.contains("| 参数29 | 描述29 |"));
        for (ParagraphSplit paragraph : paragraphs) {
            if (paragraph.getContent().contains("| 参数")) {
                assertTrue(paragraph.getContent().contains("| 名称 | 说明 |"), "数据行必须与表头同段");
            }
        }
    }

    @Test
    void smartSplit_keepsPipeLessTableIntact() {
        StringBuilder text = new StringBuilder("前置说明文字。".repeat(80)).append("\n\n");
        text.append("名称 | 说明\n--- | ---\n");
        for (int i = 0; i < 30; i++) {
            text.append("参数").append(i).append(" | 描述").append(i).append("\n");
        }

        List<ParagraphSplit> paragraphs = service.smartSplit(text.toString());

        String all = join(paragraphs);
        assertTrue(all.contains("参数0 | 描述0"));
        assertTrue(all.contains("参数29 | 描述29"));
        for (ParagraphSplit paragraph : paragraphs) {
            if (paragraph.getContent().contains("参数5 | 描述5")) {
                assertTrue(paragraph.getContent().contains("名称 | 说明"), "数据行必须与表头同段");
            }
        }
    }

    @Test
    void recursive_customPatternsDoNotShredTable() {
        String doc = "# 标题\n| 列A | 列B |\n| --- | --- |\n| 1 | 2 |\n| 3 | 4 |\n";

        List<ParagraphSplit> paragraphs = service.recursive(doc, new String[]{"(?<!\\n)\\n(?!\\n)"}, 512, false);

        assertTrue(paragraphs.stream().anyMatch(p -> p.getContent().contains("| 列A | 列B |")
                && p.getContent().contains("| 1 | 2 |")
                && p.getContent().contains("| 3 | 4 |")), "表格应整体保留");
    }

    @Test
    void recursive_customPatternsDoNotBreakImageSyntax() {
        String image = "![图 1](https://example.com/a,b(c).png \"标题\")";
        String doc = "# 标题\n" + "说明文字，重复。".repeat(60) + "\n" + image + "\n" + "结尾文字。".repeat(60);

        List<ParagraphSplit> paragraphs = service.recursive(
                doc, new String[]{"(?<!，)，(?!，)", "(?<! ) (?! )", "(?<!\\n)\\n(?!\\n)"}, 200, false);

        String all = join(paragraphs);
        assertTrue(all.contains(image), "图片语法应完整保留");
        assertFalse(all.replace(image, "").contains("!["), "不应出现被截断的图片语法");
    }

    @Test
    void recursive_customPatternsDoNotBreakLinkAndImageLink() {
        String link = "[文档 中心](https://example.com/a,b(c) \"标题\")";
        String imageLink = "[![图 2](https://example.com/i.png)](https://example.com/target)";
        String doc = "前置文字，重复。".repeat(60) + "\n" + link + "\n" + imageLink + "\n" + "结尾文字。".repeat(60);

        List<ParagraphSplit> paragraphs = service.recursive(
                doc, new String[]{"(?<!，)，(?!，)", "(?<! ) (?! )", "(?<!\\n)\\n(?!\\n)"}, 200, true);

        String all = join(paragraphs);
        assertTrue(all.contains(link), "链接语法应完整保留");
        assertTrue(all.contains(imageLink), "图片链接语法应完整保留");
    }

    @Test
    void recursive_keepsReferenceLinkAndDefinitionIntact() {
        String usage = "参见 [参考 文档][ref-1] 与 ![引用 图][ref-2] 说明。";
        String definition = "[ref-1]: https://example.com/doc \"参考 标题\"";
        String doc = "前置文字，重复。".repeat(60) + "\n" + usage + "\n" + definition + "\n";

        List<ParagraphSplit> paragraphs = service.recursive(
                doc, new String[]{"(?<!，)，(?!，)", "(?<! ) (?! )"}, 200, true);

        String all = join(paragraphs);
        assertTrue(all.contains("[参考 文档][ref-1]"), "引用式链接应完整保留");
        assertTrue(all.contains("![引用 图][ref-2]"), "引用式图片应完整保留");
        assertTrue(all.contains(definition), "引用定义行应完整保留");
    }

    @Test
    void smartSplit_keepsFencedCodeBlockWhole() {
        StringBuilder code = new StringBuilder("```java\n# 不是标题\n");
        for (int i = 0; i < 60; i++) {
            code.append("    int value").append(i).append(" = ").append(i).append(";  // 注释, 逗号\n");
        }
        code.append("```\n");
        String doc = "前置说明文字。".repeat(80) + "\n" + code + "\n后续文字。".repeat(80);

        List<ParagraphSplit> paragraphs = service.smartSplit(doc);

        List<ParagraphSplit> codeSlices = paragraphs.stream()
                .filter(p -> p.getContent().contains("int value"))
                .toList();
        assertEquals(1, codeSlices.size(), "代码块应整体保留在一个分段");
        String content = codeSlices.get(0).getContent();
        assertTrue(content.startsWith("```java"), "代码块应保留围栏");
        assertTrue(content.contains("# 不是标题"), "代码块内的 # 不应被当作标题剥离");
        assertTrue(content.contains("    int value59 = 59;"), "代码缩进不应被清洗压缩");
        assertTrue(content.trim().endsWith("```"), "代码块应完整闭合");
    }

    @Test
    void smartSplit_keepsBlockquoteWhole() {
        StringBuilder quote = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            quote.append("> 引用内容").append(i).append("，包含逗号与 空格。\n");
        }
        String doc = "前置说明文字。".repeat(80) + "\n" + quote + "\n后续文字。".repeat(80);

        List<ParagraphSplit> paragraphs = service.smartSplit(doc);

        List<ParagraphSplit> quoteSlices = paragraphs.stream()
                .filter(p -> p.getContent().contains("> 引用内容"))
                .toList();
        assertEquals(1, quoteSlices.size(), "引用块应整体保留在一个分段");
        assertTrue(quoteSlices.get(0).getContent().contains("> 引用内容59"));
    }

    @Test
    void recursive_keepsCodeBlockAndInlineCodeIntact() {
        String doc = "前置文字，重复。".repeat(60) + "\n"
                + "行内代码 `a, b (c)` 结束。\n"
                + "```\n# 注释, 逗号\n第二行\n```\n";

        List<ParagraphSplit> paragraphs = service.recursive(
                doc, new String[]{"(?<!，)，(?!，)", "(?<! ) (?! )", "(?<!\\n)\\n(?!\\n)"}, 200, true);

        String all = join(paragraphs);
        assertTrue(all.contains("`a, b (c)`"), "行内代码应完整保留");
        assertTrue(all.contains("# 注释, 逗号"), "代码块内容应完整保留");
    }

    @Test
    void recursive_doesNotJoinLevelOneHeadingWithLevelTwoHeading() {
        String doc = "# 一级标题\n## 二级标题\n正文内容。\n";
        String[] patterns = {
                "(?<=^)# .*|(?<=\\n)# .*",
                "(?<=\\n)(?<!#)## (?!#).*|(?<=^)(?<!#)## (?!#).*"
        };

        List<ParagraphSplit> paragraphs = service.recursive(doc, patterns, 512, false);

        List<ParagraphSplit> body = paragraphs.stream()
                .filter(p -> p.getContent().contains("正文内容"))
                .toList();
        assertEquals(1, body.size());
        assertEquals(" 二级标题", body.get(0).getTitle());
    }

    @Test
    void smartSplit_doesNotJoinLevelOneHeadingWithLevelTwoHeading() {
        String doc = "# 一级标题\n## 二级标题\n正文内容。\n";

        List<ParagraphSplit> body = service.smartSplit(doc).stream()
                .filter(p -> p.getContent().contains("正文内容"))
                .toList();

        assertEquals(1, body.size());
        assertEquals(" 二级标题", body.get(0).getTitle());
    }

    @Test
    void split_smartModeSplitsByHeadingTree() {
        String doc = "# 一级标题\n## 二级标题\n正文内容。\n";

        List<ParagraphSplit> paragraphs = service.split(doc, Split.builder().mode("smart").limit(512).build());

        List<ParagraphSplit> body = paragraphs.stream()
                .filter(p -> p.getContent().contains("正文内容"))
                .toList();
        assertEquals(1, body.size());
        assertEquals(" 二级标题", body.get(0).getTitle());
    }

    @Test
    void split_advancedModeSplitsByCustomPatterns() {
        String doc = "第一段内容。\n第二段内容。\n第三段内容。\n";
        Split split = Split.builder()
                .mode("advanced")
                .patterns(List.of("(?<!\\n)\\n(?!\\n)"))
                .limit(512)
                .build();

        List<ParagraphSplit> paragraphs = service.split(doc, split);

        assertEquals(3, paragraphs.size());
        assertEquals("第一段内容。", paragraphs.get(0).getContent());
        assertEquals("第三段内容。", paragraphs.get(2).getContent());
    }

    @Test
    void split_keepsAtomicBlocksWholeAndUncleaned() {
        String doc = "前置文字。\n"
                + "| 名称 | 说明 |\n| --- | --- |\n| 参数 | 描述 |\n"
                + "```java\n# 不是标题\n    int value = 1;\n```\n";
        Split split = Split.builder().mode("smart").limit(512).autoClean(true).build();

        List<ParagraphSplit> paragraphs = service.split(doc, split);

        List<ParagraphSplit> tables = paragraphs.stream()
                .filter(p -> p.getContent().contains("| 参数 | 描述 |"))
                .toList();
        assertEquals(1, tables.size(), "表格应整体保留在一个分段");
        assertTrue(tables.get(0).getContent().contains("| 名称 | 说明 |"), "数据行必须与表头同段");

        List<ParagraphSplit> codes = paragraphs.stream()
                .filter(p -> p.getContent().contains("int value"))
                .toList();
        assertEquals(1, codes.size(), "代码块应整体保留在一个分段");
        assertTrue(codes.get(0).getContent().contains("# 不是标题"), "代码块内的 # 不应被清洗");
        assertTrue(codes.get(0).getContent().contains("    int value = 1;"), "代码缩进不应被清洗压缩");
    }

    @Test
    void split_fillsChunksByChildLength() {
        String doc = "句子内容。".repeat(200);
        Split split = Split.builder().mode("smart").limit(100).childLength(50).build();

        List<ParagraphSplit> paragraphs = service.split(doc, split);

        assertFalse(paragraphs.isEmpty());
        assertTrue(paragraphs.stream().allMatch(p -> p.getContent().length() <= 100), "段落长度不应超过 limit");
        assertTrue(paragraphs.stream().allMatch(p -> p.getChunks() != null && !p.getChunks().isEmpty()),
                "配置 childLength 后应生成子块");
        assertTrue(paragraphs.stream().flatMap(p -> p.getChunks().stream()).allMatch(chunk -> chunk.length() <= 50),
                "子块长度不应超过 childLength");
    }

    @Test
    void split_keepsChunksNullWithoutChildLength() {
        List<ParagraphSplit> paragraphs = service.split("正文内容。",
                Split.builder().mode("smart").limit(512).build());

        assertEquals(1, paragraphs.size());
        assertNull(paragraphs.get(0).getChunks(), "未配置 childLength 时不生成子块");
    }

    @Test
    void split_chunksKeepAtomicBlockWhole() {
        String doc = "| 名称 | 说明 |\n| --- | --- |\n| 参数 | 描述 |\n";
        Split split = Split.builder().mode("smart").limit(512).childLength(20).build();

        List<ParagraphSplit> paragraphs = service.split(doc, split);

        ParagraphSplit table = paragraphs.stream()
                .filter(p -> p.getContent().contains("| 参数 | 描述 |"))
                .findFirst()
                .orElseThrow();
        assertEquals(1, table.getChunks().size(), "原子块应整体作为一个子块");
        assertTrue(table.getChunks().get(0).contains("| 名称 | 说明 |"));
    }

    @Test
    void split_chunksKeepInlineSyntaxIntact() {
        String image = "![图 1](https://example.com/a,b(c).png \"标题\")";
        String doc = "前置说明文字。".repeat(30) + image + "结尾文字。".repeat(30);
        Split split = Split.builder().mode("smart").limit(512).childLength(60).build();

        List<String> chunks = service.split(doc, split).stream()
                .flatMap(p -> p.getChunks().stream())
                .toList();

        for (String chunk : chunks) {
            if (chunk.contains("![")) {
                assertTrue(chunk.contains(image), "图片语法不应被子块切断");
            }
        }
    }

    @Test
    void split_rejectsUnknownMode() {
        Split split = Split.builder().mode("unknown").build();

        assertThrows(ApiException.class, () -> service.split("正文内容。", split));
    }

    private static String join(List<ParagraphSplit> paragraphs) {
        StringBuilder sb = new StringBuilder();
        for (ParagraphSplit paragraph : paragraphs) {
            sb.append(paragraph.getContent()).append("\n");
        }
        return sb.toString();
    }
}
