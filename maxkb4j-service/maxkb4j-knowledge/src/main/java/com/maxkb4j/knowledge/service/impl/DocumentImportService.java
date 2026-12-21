package com.maxkb4j.knowledge.service.impl;

import com.maxkb4j.common.domain.dto.OssFile;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.common.exception.FileLimitExceededException;
import com.maxkb4j.knowledge.consts.KnowledgeType;
import com.maxkb4j.knowledge.dto.DocumentSimple;
import com.maxkb4j.knowledge.dto.DocumentProcessDTO;
import com.maxkb4j.knowledge.entity.DocumentEntity;
import com.maxkb4j.knowledge.entity.KnowledgeEntity;
import com.maxkb4j.knowledge.handler.DocumentHandler;
import com.maxkb4j.knowledge.mapper.KnowledgeMapper;
import com.maxkb4j.knowledge.service.DocumentWriteService;
import com.maxkb4j.knowledge.service.IDocumentService;
import com.maxkb4j.knowledge.service.IDocumentParseApi;
import com.maxkb4j.knowledge.service.IDocumentSplitApi;
import com.maxkb4j.knowledge.service.IDocumentWebApi;
import com.maxkb4j.knowledge.util.FilePathSecurityUtil;
import com.maxkb4j.knowledge.vo.DocFileVO;
import com.maxkb4j.knowledge.vo.TextSegmentVO;
import com.maxkb4j.oss.service.IOssFileApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * 文档导入服务：负责文件导入（QA / 表格）、Web 文档创建与同步、切分预览，
 * 自 {@link DocumentServiceImpl} 拆分而来。
 *
 * @author tarzan
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentImportService {

    static final int ZIP_ENTRY_COUNT_LIMIT = 1000;
    static final long ZIP_ENTRY_SIZE_LIMIT = 100L * 1024 * 1024;
    static final long ZIP_TOTAL_SIZE_LIMIT = 100L * 1024 * 1024;
    private static final int COPY_BUFFER_SIZE = 8192;

    private final IDocumentService documentService;
    private final IDocumentParseApi documentParseApi;
    private final IDocumentSplitApi documentSplitApi;
    private final IOssFileApi ossFileApi;
    private final IDocumentWebApi documentWebApi;
    private final DocumentWriteService documentWriteService;
    private final DocumentHandler documentHandler;
    private final KnowledgeMapper knowledgeMapper;

    @Transactional(rollbackFor = Exception.class)
    public void importQa(String knowledgeId, MultipartFile[] files) throws IOException {
        if (checkFileLimit(knowledgeId, files)) {
            throw new FileLimitExceededException("common.file.limit.exceeded");
        }
        if (files == null) return;
        List<DocumentSimple> docs = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            String fileName = file.getOriginalFilename();
            if (fileName == null) continue;
            // 验证文件名安全性
            if (FilePathSecurityUtil.illegalityFileName(fileName)) {
                continue; // 跳过非法文件
            }
            if (fileName.toLowerCase().endsWith(".zip")) {
                docs.addAll(documentHandler.processZipQaFile(file));
            } else {
                docs.addAll(documentHandler.processQaFile(file.getBytes(), fileName));
            }
        }
        // 将解析的文档保存到数据库
        if (!docs.isEmpty()) {
            documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.BASE, docs);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void importTable(String knowledgeId, MultipartFile[] files) throws IOException {
        if (checkFileLimit(knowledgeId, files)) {
            throw new FileLimitExceededException("common.file.limit.exceeded");
        }
        if (files == null) return;
        List<DocumentSimple> docs = new ArrayList<>();
        for (MultipartFile uploadFile : files) {
            if (uploadFile == null || uploadFile.isEmpty()) continue;
            String originalFilename = uploadFile.getOriginalFilename();
            if (originalFilename == null) continue;

            // 验证文件名安全性
            if (FilePathSecurityUtil.illegalityFileName(originalFilename)) {
                continue; // 跳过非法文件
            }

            docs.addAll(documentHandler.processTable(uploadFile.getBytes(), originalFilename));
        }
        // 将解析的文档保存到数据库
        if (!docs.isEmpty()) {
            documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.BASE, docs);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void createWebDoc(String knowledgeId, List<String> sourceUrlList, String selector) {
        for (String sourceUrl : sourceUrlList) {
            // HTTP 抓网页移至事务外，避免长事务
            List<DocumentSimple> docs = documentWebApi.getWebDocuments(sourceUrl, selector, false);
            documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.WEB, docs);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void syncWebDoc(String knowledgeId, String docId) {
        DocumentEntity doc = documentService.getByKnowledgeIdAndId(knowledgeId, docId);
        if (doc == null || doc.getMeta() == null) return;
        String sourceUrl = doc.getMeta().getString("sourceUrl");
        String selector = doc.getMeta().getString("selector");
        if (StringUtils.isAnyBlank(sourceUrl, selector)) return;
        // HTTP 抓网页移至事务外，避免长事务
        List<DocumentSimple> docs = documentWebApi.getWebDocuments(sourceUrl, selector, false);
        documentService.deleteDocByIds(knowledgeId, List.of(docId));
        documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.WEB, docs);
    }

    public List<TextSegmentVO> split(String knowledgeId, MultipartFile[] files, String[] patterns, Integer limit, Boolean withFilter) throws IOException {
        if (checkFileLimit(knowledgeId, files)) {
            throw new FileLimitExceededException("common.file.limit.exceeded");
        }
        List<SourceFile> sourceFiles = new ArrayList<>();
        if (files == null) return new ArrayList<>();
        long[] totalUncompressedSize = new long[1];
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            String name = file.getOriginalFilename();
            if (name == null) continue;
            // 验证文件名安全性
            if (FilePathSecurityUtil.illegalityFileName(name)) {
                log.warn("非法的文件名: {}", name);
                continue; // 跳过非法文件
            }
            if (name.toLowerCase().endsWith(".zip")) {
                // 预览上传：保存源文件，sourceFileId 传 null，由切分流程统一存储
                expandZip(name, file.getInputStream(), "", null, sourceFiles, totalUncompressedSize);
            } else {
                sourceFiles.add(new SourceFile(null, new DocFileVO(name, file.getBytes(), file.getContentType())));
            }
        }
        return splitSourceFiles(sourceFiles, patterns, limit, withFilter);
    }

    /**
     * 根据已上传的文件 ID 切分文档（预览），直接复用已上传的源文件 ID，不重复存储。
     * 切分参数取自 doc_strategy.split：patterns、limit、auto_clean。
     */
    public List<TextSegmentVO> splitByFileIds(String knowledgeId, DocumentProcessDTO dto) throws IOException {
        if (dto == null) {
            throw new ApiException("common.illegal.argument");
        }
        List<SourceFile> sourceFiles = loadUploadedFiles(knowledgeId, dto.getFileIdList());
        DocumentProcessDTO.Split split = dto.getDocStrategy() == null ? null : dto.getDocStrategy().getSplit();
        List<String> patternList = split == null ? null : split.getPatterns();
        String[] patterns = CollectionUtils.isEmpty(patternList) ? null : patternList.toArray(new String[0]);
        Integer limit = split == null ? null : split.getLimit();
        Boolean withFilter = split == null ? null : split.getAutoClean();
        return splitSourceFiles(sourceFiles, patterns, limit, withFilter);
    }

    /**
     * 根据已上传的文件 ID 切分文本文件并创建文档。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean importByFileIds(String knowledgeId, List<String> fileIds) throws IOException {
        List<SourceFile> sourceFiles = loadUploadedFiles(knowledgeId, fileIds);
        List<TextSegmentVO> segments = splitSourceFiles(sourceFiles, null, null, null);
        List<DocumentSimple> docs = new ArrayList<>();
        for (TextSegmentVO segment : segments) {
            if (CollectionUtils.isEmpty(segment.getContent())) {
                continue;
            }
            DocumentSimple doc = new DocumentSimple();
            doc.setName(segment.getName());
            doc.setParagraphs(segment.getContent());
            doc.setSourceFileId(segment.getSourceFileId());
            docs.add(doc);
        }
        if (docs.isEmpty()) {
            throw new ApiException("knowledge.document.import.no.paragraphs");
        }
        return documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.BASE, docs);
    }

    /**
     * 根据已上传的文件 ID 导入表格文件并创建文档。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean importTableByFileIds(String knowledgeId, List<String> fileIds) throws IOException {
        // 表格文件不做 ZIP 展开，与文件上传导入保持一致
        List<SourceFile> sourceFiles = loadUploadedFiles(knowledgeId, fileIds, false);
        List<DocumentSimple> docs = new ArrayList<>();
        for (SourceFile sourceFile : sourceFiles) {
            DocFileVO file = sourceFile.file();
            if (!documentHandler.isExcelOrCsv(file.getName())) {
                throw new ApiException("knowledge.document.file.format.not.support");
            }
            docs.addAll(documentHandler.processTable(file.getBytes(), file.getName(), sourceFile.fileId()));
        }
        // 将解析的文档保存到数据库
        return documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.BASE, docs);
    }

    /**
     * 根据已上传的文件 ID 导入 QA 文件并创建文档。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean importQaByFileIds(String knowledgeId, List<String> fileIds) throws IOException {
        // QA 文件的 ZIP 压缩包由解析流程处理，此处不做展开，与文件上传导入保持一致
        List<SourceFile> sourceFiles = loadUploadedFiles(knowledgeId, fileIds, false);
        List<DocumentSimple> docs = new ArrayList<>();
        for (SourceFile sourceFile : sourceFiles) {
            DocFileVO file = sourceFile.file();
            String name = file.getName();
            if (name.toLowerCase().endsWith(".zip")) {
                docs.addAll(documentHandler.processZipQaFile(file.getBytes(), sourceFile.fileId()));
            } else {
                if (!documentHandler.isExcelOrCsv(name)) {
                    throw new ApiException("knowledge.document.file.format.not.support");
                }
                docs.addAll(documentHandler.processQaFile(file.getBytes(), name, sourceFile.fileId()));
            }
        }
        // 将解析的文档保存到数据库
        return documentWriteService.batchCreateDocs(knowledgeId, KnowledgeType.BASE, docs);
    }

    /**
     * 加载已上传的源文件，并校验知识库、文件数量与大小限制。
     */
    private List<SourceFile> loadUploadedFiles(String knowledgeId, List<String> fileIds) throws IOException {
        return loadUploadedFiles(knowledgeId, fileIds, true);
    }

    /**
     * 加载已上传的源文件，并校验知识库、文件数量与大小限制。
     *
     * @param expandZip 是否展开 ZIP 压缩包
     */
    private List<SourceFile> loadUploadedFiles(String knowledgeId, List<String> fileIds, boolean expandZip) throws IOException {
        if (CollectionUtils.isEmpty(fileIds)) {
            throw new ApiException("common.illegal.argument");
        }
        if (new HashSet<>(fileIds).size() != fileIds.size()) {
            throw new ApiException("knowledge.document.file.duplicate");
        }
        KnowledgeEntity knowledge = knowledgeMapper.selectById(knowledgeId);
        if (Objects.isNull(knowledge)) {
            throw new ApiException("knowledge.not.exists");
        }
        if (fileIds.size() > knowledge.getFileCountLimit()) {
            throw new FileLimitExceededException("common.file.limit.exceeded");
        }
        long fileSizeLimitBytes = (long) knowledge.getFileSizeLimit() * 1024 * 1024;
        List<SourceFile> sourceFiles = new ArrayList<>();
        long[] totalUncompressedSize = new long[1];
        for (String fileId : fileIds) {
            OssFile ossFile = ossFileApi.getFile(fileId);
            if (ossFile == null || StringUtils.isBlank(ossFile.getName())) {
                throw new ApiException("knowledge.document.file.not.exists");
            }
            String name = ossFile.getName();
            // 验证文件名安全性
            if (FilePathSecurityUtil.illegalityFileName(name)) {
                log.warn("非法的文件名: {}", name);
                continue; // 跳过非法文件
            }
            byte[] bytes = ossFileApi.getBytes(fileId);
            if (bytes.length > fileSizeLimitBytes) {
                throw new FileLimitExceededException("common.file.limit.exceeded");
            }
            // 直接导入复用已上传的文件 ID
            if (expandZip && name.toLowerCase().endsWith(".zip")) {
                expandZip(name, new ByteArrayInputStream(bytes), null, fileId, sourceFiles, totalUncompressedSize);
            } else {
                sourceFiles.add(new SourceFile(fileId, new DocFileVO(name, bytes, null)));
            }
        }
        return sourceFiles;
    }

    /**
     * 展开 ZIP 压缩包为多个待切分的文件流。
     *
     * @param sourceFileId 已上传的源文件 ID，为 null 时由切分流程重新存储源文件
     */
    private void expandZip(String name, InputStream input, String contentType, String sourceFileId,
                           List<SourceFile> sourceFiles, long[] totalUncompressedSize) throws IOException {
        int entryCount = 0;
        try (ZipArchiveInputStream zis = new ZipArchiveInputStream(input)) {
            ZipArchiveEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (++entryCount > ZIP_ENTRY_COUNT_LIMIT) {
                    throw new FileLimitExceededException("common.file.zip.entry.count.exceeded", ZIP_ENTRY_COUNT_LIMIT);
                }
                long remainingTotalSize = ZIP_TOTAL_SIZE_LIMIT - totalUncompressedSize[0];
                if (entry.isDirectory()) {
                    totalUncompressedSize[0] += copyBounded(zis, OutputStream.nullOutputStream(),
                            ZIP_ENTRY_SIZE_LIMIT, remainingTotalSize);
                    continue;
                }
                // 验证压缩包内文件名的安全性
                String entryName = FilePathSecurityUtil.normalizeFilePath(entry.getName());
                if (entryName == null) {
                    totalUncompressedSize[0] += copyBounded(zis, OutputStream.nullOutputStream(),
                            ZIP_ENTRY_SIZE_LIMIT, remainingTotalSize);
                    log.warn("压缩包中存在非法的文件路径: {}", entry.getName());
                    continue; // 跳过非法文件
                }
                try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    totalUncompressedSize[0] += copyBounded(zis, output, ZIP_ENTRY_SIZE_LIMIT, remainingTotalSize);
                    sourceFiles.add(new SourceFile(sourceFileId, new DocFileVO(entryName, output.toByteArray(), contentType)));
                } catch (java.io.EOFException e) {
                    log.warn("压缩包中文件 {} 读取不完整，停止读取当前压缩包: {}", entryName, e.getMessage());
                    throw e;
                }
            }
        } catch (java.io.EOFException e) {
            log.warn("ZIP文件 {} 格式异常或已损坏，部分文件可能未读取: {}", name, e.getMessage());
        }
    }

    /**
     * 解析文本并切分，sourceFileId 为 null 时先存储源文件。
     */
    private List<TextSegmentVO> splitSourceFiles(List<SourceFile> sourceFiles, String[] patterns, Integer limit, Boolean withFilter) {
        List<TextSegmentVO> result = new ArrayList<>();
        for (SourceFile sourceFile : sourceFiles) {
            DocFileVO fs = sourceFile.file();
            TextSegmentVO vo = new TextSegmentVO();
            vo.setName(fs.getName());
            String fileId = sourceFile.fileId() != null
                    ? sourceFile.fileId()
                    : ossFileApi.storeFile(fs.getBytes(), fs.getName(), fs.getContentType());
            String text = documentParseApi.extractText(fs.getName(), new ByteArrayInputStream(fs.getBytes()));
            vo.setContent(documentSplitApi.split(text, patterns, limit, withFilter));
            vo.setSourceFileId(fileId);
            result.add(vo);
        }
        return result;
    }

    /**
     * 待切分的源文件：fileId 为已上传的源文件 ID（预览上传时为 null）。
     */
    private record SourceFile(String fileId, DocFileVO file) {
    }

    static long copyBounded(InputStream input, OutputStream output, long maxEntrySize,
                            long remainingTotalSize) throws IOException {
        long entrySize = 0;
        byte[] buffer = new byte[COPY_BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (read > maxEntrySize - entrySize) {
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

    private boolean checkFileLimit(String id, MultipartFile[] files) {
        // 检查文件数量
        if (files == null || files.length == 0) {
            return false;
        }
        KnowledgeEntity knowledge = knowledgeMapper.selectById(id);
        if (Objects.isNull(knowledge)) {
            return false;
        }
        int fileSizeLimit = knowledge.getFileSizeLimit();
        int fileCountLimit = knowledge.getFileCountLimit();
        if (files.length > fileCountLimit) {
            return true;
        }
        // 预计算字节上限（避免循环内重复计算）
        long fileSizeLimitBytes = (long) fileSizeLimit * 1024 * 1024;
        // 收集超限文件的序号（从1开始）
        List<Integer> overLimitIndices = new ArrayList<>();
        for (int i = 0; i < files.length; i++) {
            MultipartFile file = files[i];
            if (file != null && file.getSize() > fileSizeLimitBytes) {
                overLimitIndices.add(i + 1);
            }
        }
        // 若有超限文件，返回提示
        return !overLimitIndices.isEmpty();
    }
}
