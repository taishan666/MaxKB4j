package com.maxkb4j.knowledge.handler;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelReader;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.read.metadata.ReadSheet;
import com.alibaba.fastjson.JSON;
import com.maxkb4j.common.exception.FileLimitExceededException;
import com.maxkb4j.knowledge.util.EncodingDetectUtil;
import com.maxkb4j.knowledge.util.FilePathSecurityUtil;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import com.maxkb4j.knowledge.excel.KnowledgeExcel;
import com.maxkb4j.knowledge.listener.ExcelDataListener;
import com.maxkb4j.oss.service.IOssFileApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.lang3.StringUtils;
import org.apache.tika.io.TikaInputStream;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.charset.Charset;
import java.util.*;

/**
 * 文档处理器
 * 处理文档上传、解析、导入等操作
 *
 * @author tarzan
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentHandler {

    private final IOssFileApi ossFileApi;

    /** ZIP 条目数量上限 */
    private static final int ZIP_ENTRY_COUNT_LIMIT = 1000;
    /** 单个 ZIP 条目解压后大小上限：100MB */
    private static final long ZIP_ENTRY_SIZE_LIMIT = 100L * 1024 * 1024;
    /** ZIP 全部条目解压后总大小上限：100MB，防止多个条目叠加构成解压炸弹 */
    private static final long ZIP_TOTAL_SIZE_LIMIT = 100L * 1024 * 1024;
    private static final int READ_BUFFER_SIZE = 8192;

    /**
     * 处理ZIP格式的QA文件
     */
    public List<DocumentSimple> processZipQaFile(MultipartFile zipFile) throws IOException {
        try (InputStream fis = zipFile.getInputStream()) {
            return processZipQaFile(fis, null);
        }
    }

    /**
     * 处理ZIP格式的QA文件
     *
     * @param sourceFileId 已上传的源文件 ID，为 null 时重新存储源文件
     */
    public List<DocumentSimple> processZipQaFile(byte[] zipBytes, String sourceFileId) throws IOException {
        try (InputStream input = new ByteArrayInputStream(zipBytes)) {
            return processZipQaFile(input, sourceFileId);
        }
    }

    private List<DocumentSimple> processZipQaFile(InputStream input, String sourceFileId) throws IOException {
        List<DocumentSimple> docs = new ArrayList<>();
        // 全部条目有界读取：条目数、单条目解压大小、累计解压大小三重上限，防止解压炸弹撑爆内存
        long totalUncompressedSize = 0;
        int entryCount = 0;
        try (ZipArchiveInputStream zipIn = new ZipArchiveInputStream(input)) {
            ArchiveEntry entry;
            while ((entry = zipIn.getNextEntry()) != null) {
                if (++entryCount > ZIP_ENTRY_COUNT_LIMIT) {
                    throw new FileLimitExceededException("common.file.zip.entry.count.exceeded", ZIP_ENTRY_COUNT_LIMIT);
                }
                long remainingTotalSize = ZIP_TOTAL_SIZE_LIMIT - totalUncompressedSize;
                if (entry.isDirectory() || !isExcelOrCsv(entry.getName())) {
                    totalUncompressedSize += copyBounded(zipIn, OutputStream.nullOutputStream(), remainingTotalSize);
                    continue;
                }
                // 防止路径穿越攻击
                String entryName = FilePathSecurityUtil.normalizeFilePath(entry.getName());
                if (entryName == null) {
                    totalUncompressedSize += copyBounded(zipIn, OutputStream.nullOutputStream(), remainingTotalSize);
                    log.warn("非法的文件路径: {}", entry.getName());
                    continue;
                }
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    totalUncompressedSize += copyBounded(zipIn, output, remainingTotalSize);
                    docs.addAll(processQaFile(output.toByteArray(), entryName, sourceFileId));
                }
                break;
            }
        }
        return docs;
    }

    /**
     * 有界读取当前条目：单条目及全包累计解压字节数任一超限立即失败，防止ZIP炸弹导致OOM
     */
    private long copyBounded(InputStream input, OutputStream output, long remainingTotalSize) throws IOException {
        long entrySize = 0;
        byte[] buffer = new byte[READ_BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (read > ZIP_ENTRY_SIZE_LIMIT - entrySize) {
                throw new FileLimitExceededException("common.file.zip.entry.size.exceeded",
                        ZIP_ENTRY_SIZE_LIMIT / 1024 / 1024);
            }
            if (read > remainingTotalSize - entrySize) {
                throw new FileLimitExceededException("common.file.zip.total.size.exceeded",
                        ZIP_TOTAL_SIZE_LIMIT / 1024 / 1024);
            }
            output.write(buffer, 0, read);
            entrySize += read;
        }
        return entrySize;
    }

    /**
     * 判断文件名是否为Excel或CSV格式
     */
    public boolean isExcelOrCsv(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase();
        return lower.endsWith(".xls") || lower.endsWith(".xlsx") || lower.endsWith(".csv");
    }

    /**
     * 检测 CSV 文件编码，检测失败时回退为 UTF-8。
     */
    private String detectCsvCharset(byte[] bytes) {
        return EncodingDetectUtil.detect(bytes).name();
    }

    /**
     * 处理QA文件（Excel或CSV）
     *
     * @return 解析后的文档列表
     */
    public List<DocumentSimple> processQaFile(byte[] bytes, String fileName) {
        return processQaFile(bytes, fileName, null);
    }

    /**
     * 处理QA文件（Excel或CSV）
     *
     * @param sourceFileId 已上传的源文件 ID，为 null 时重新存储源文件
     * @return 解析后的文档列表
     */
    public List<DocumentSimple> processQaFile(byte[] bytes, String fileName, String sourceFileId) {
        // 验证文件名安全性
        if (FilePathSecurityUtil.illegalityFileName(fileName)) {
            log.warn("非法的文件名: {}", fileName);
            throw new IllegalArgumentException("非法文件名");
        }
        List<DocumentSimple> docs = new ArrayList<>();
        // 判断是否为 CSV 文件（不区分大小写）
        boolean isCsv = fileName.toLowerCase().endsWith(".csv");
        String fileId = StringUtils.isNotBlank(sourceFileId) ? sourceFileId : ossFileApi.storeFile(bytes, fileName, null);
        if (isCsv) {
            DocumentSimple docSimple = new DocumentSimple();
            docSimple.setName(fileName);
            docSimple.setSourceFileId(fileId);
            List<ParagraphSimple> paragraphs = new ArrayList<>();
            // === 处理 CSV 文件 ===
            String charsetName = detectCsvCharset(bytes);
            log.info("检测到 CSV 文件编码: {}", charsetName);
            // 使用检测到的编码读取 CSV（检测失败时已回退为 UTF-8）
            try (TikaInputStream tikaStream = TikaInputStream.get(bytes);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(tikaStream, Charset.forName(charsetName)))) {
                CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
                        .setHeader().setSkipHeaderRecord(true)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .get();
                CSVParser csvParser = csvFormat.parse(reader);
                for (CSVRecord record : csvParser) {
                    // 列数不足的行跳过，避免越界（至少需要 title + content 两列）
                    if (record.size() < 2) {
                        continue;
                    }
                    ParagraphSimple paragraph = ParagraphSimple.builder()
                            .title(record.get(0))
                            .content(record.get(1))
                            .build();
                    if (record.size() > 2 && StringUtils.isNotBlank(record.get(2))) {
                        String[] problems = record.get(2).split("\n");
                        paragraph.setProblemList(new ArrayList<>(Arrays.asList(problems)));
                    }
                    paragraphs.add(paragraph);
                }
                docSimple.setParagraphs(paragraphs);
                docs.add(docSimple);
            } catch (IOException e) {
                log.warn("CSV 文件解析失败: {}", e.getMessage(), e);
            }
        } else {
            // === 原有 Excel 逻辑保持不变 ===
            ExcelDataListener<KnowledgeExcel> dataListener = new ExcelDataListener<>();
            try (ExcelReader excelReader = EasyExcel.read(new ByteArrayInputStream(bytes), KnowledgeExcel.class, dataListener).build()) {
                List<ReadSheet> sheets = excelReader.excelExecutor().sheetList();
                for (ReadSheet sheet : sheets) {
                    DocumentSimple docSimple = new DocumentSimple();
                    String sheetName = StringUtils.defaultIfBlank(sheet.getSheetName(), fileName);
                    docSimple.setName(sheetName);
                    docSimple.setSourceFileId(fileId);
                    List<ParagraphSimple> paragraphs = new ArrayList<>();
                    log.info("正在读取 Sheet: {}", sheet.getSheetName());
                    excelReader.read(sheet);
                    List<KnowledgeExcel> dataList = dataListener.getDataList();
                    for (KnowledgeExcel data : dataList) {
                        log.info("在Sheet {} 中读取到一条数据: {}", sheet.getSheetName(), JSON.toJSONString(data));
                        ParagraphSimple paragraph = ParagraphSimple.builder()
                                .title(data.getTitle())
                                .content(data.getContent())
                                .build();
                        if (StringUtils.isNotBlank(data.getProblems())) {
                            String[] problems = data.getProblems().split("\n");
                            paragraph.setProblemList(new ArrayList<>(Arrays.asList(problems)));
                        }
                        paragraphs.add(paragraph);
                    }
                    docSimple.setParagraphs(paragraphs);
                    docs.add(docSimple);
                    dataListener.clear();
                }
            } catch (Exception e) {
                log.error("读取 Excel 失败: {}", e.getMessage(), e);
                throw new RuntimeException("读取 Excel 失败", e);
            }
        }
        // 返回解析的文档列表
        return docs;
    }

    /**
     * 处理表格文件（Excel或CSV）
     *
     * @return 解析后的文档列表
     */
    public List<DocumentSimple> processTable(byte[] bytes, String fileName) {
        return processTable(bytes, fileName, null);
    }

    /**
     * 处理表格文件（Excel或CSV）
     *
     * @param sourceFileId 已上传的源文件 ID，为 null 时重新存储源文件
     * @return 解析后的文档列表
     */
    public List<DocumentSimple> processTable(byte[] bytes, String fileName, String sourceFileId) {
        // 验证文件名安全性
        if (FilePathSecurityUtil.illegalityFileName(fileName)) {
            log.warn("非法的文件名: {}", fileName);
            throw new IllegalArgumentException("非法文件名");
        }
        List<DocumentSimple> docs = new ArrayList<>();
        // 判断是否为 CSV 文件（不区分大小写）
        boolean isCsv = fileName.toLowerCase().endsWith(".csv");
        String fileId = StringUtils.isNotBlank(sourceFileId) ? sourceFileId : ossFileApi.storeFile(bytes, fileName, null);
        DocumentSimple docSimple = new DocumentSimple();
        docSimple.setName(fileName);
        docSimple.setSourceFileId(fileId);
        List<ParagraphSimple> paragraphs = new ArrayList<>();
        if (isCsv) {
            // === 处理 CSV 文件 ===
            String charsetName = detectCsvCharset(bytes);
            log.info("检测到 CSV 文件编码: {}", charsetName);
            // 使用检测到的编码读取 CSV（检测失败时已回退为 UTF-8）
            try (TikaInputStream tikaStream = TikaInputStream.get(bytes);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(tikaStream, Charset.forName(charsetName)))) {
                CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
                        .setHeader().setSkipHeaderRecord(true)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .get();
                CSVParser csvParser = csvFormat.parse(reader);
                List<String> headerNames = csvParser.getHeaderNames();
                for (CSVRecord record : csvParser) {
                    List<String> row = new ArrayList<>();
                    for (String headerName : headerNames) {
                        row.add(headerName + ":" + record.get(headerName));
                    }
                    ParagraphSimple paragraph = ParagraphSimple.builder()
                            .title("")
                            .content(String.join("|", row))
                            .build();
                    paragraphs.add(paragraph);
                }
                docSimple.setParagraphs(paragraphs);
                docs.add(docSimple);
            } catch (IOException e) {
                log.warn("CSV 文件解析失败: {}", e.getMessage(), e);
            }
        } else {
            // === 原有 Excel 逻辑保持不变 ===
            EasyExcel.read(new ByteArrayInputStream(bytes), new AnalysisEventListener<Map<Integer, String>>() {
                Map<Integer, String> headMap = new LinkedHashMap<>();

                // 表头信息会在此方法中获取；空表头单元格（缺键或 null 值）补齐为占位名，避免后续拼出 "null:值"
                @Override
                public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
                    Map<Integer, String> normalized = new LinkedHashMap<>();
                    int lastCol = -1;
                    for (Integer key : headMap.keySet()) {
                        lastCol = Math.max(lastCol, key);
                    }
                    for (int i = 0; i <= lastCol; i++) {
                        String header = headMap.get(i);
                        normalized.put(i, header == null || header.trim().isEmpty() ? "列" + (i + 1) : header);
                    }
                    this.headMap = normalized;
                }

                // 每一行数据都会调用此方法
                @Override
                public void invoke(Map<Integer, String> data, AnalysisContext context) {
                    // String sheetName = context.readSheetHolder().getSheetName();
                    List<String> row = new ArrayList<>();
                    for (Integer i : data.keySet()) {
                        String value = data.get(i) == null ? "" : data.get(i);
                        String header = headMap.get(i);
                        row.add((header == null ? "列" + (i + 1) : header) + ":" + value);
                    }
                    ParagraphSimple paragraph = ParagraphSimple.builder()
                            .title("")
                            .content(String.join("|", row))
                            .build();
                    paragraphs.add(paragraph);
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext analysisContext) {
                    log.info("所有数据解析完成！");
                }
            }).doReadAll();
            docSimple.setParagraphs(paragraphs);
            docs.add(docSimple);
        }
        // 返回解析的文档列表
        return docs;
    }

}