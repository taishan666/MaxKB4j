package com.maxkb4j.knowledge.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.maxkb4j.common.exception.ApiException;
import com.maxkb4j.knowledge.entity.DocumentTagEntity;
import com.maxkb4j.knowledge.entity.TagEntity;
import com.maxkb4j.knowledge.mapper.TagMapper;
import com.maxkb4j.knowledge.service.IDocumentTagService;
import com.maxkb4j.knowledge.service.ITagService;
import com.maxkb4j.knowledge.vo.TagVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class TagServiceImpl extends ServiceImpl<TagMapper, TagEntity> implements ITagService {

    private final IDocumentTagService documentTagService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteTagId(String tagId) {
        documentTagService.lambdaUpdate().eq(DocumentTagEntity::getTagId, tagId).remove();
        return this.removeById(tagId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean batchDelete(List<String> tagIds) {
        documentTagService.lambdaUpdate().in(DocumentTagEntity::getTagId, tagIds).remove();
        return this.removeByIds(tagIds);
    }

    @Override
    public List<TagVO> listTags(String id, String name) {
        return baseMapper.listTags(id, name);
    }

    @Override
    public Boolean docsDelete(String tagId, List<String> docIds) {
        return documentTagService.lambdaUpdate().eq(DocumentTagEntity::getTagId, tagId).in(DocumentTagEntity::getDocumentId, docIds).remove();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addTags(String knowledgeId, List<TagEntity> tags) {
        if (CollectionUtils.isEmpty(tags)) {
            return true;
        }
        Set<String> keys = tags.stream().map(TagEntity::getKey).collect(Collectors.toSet());
        Set<String> values = tags.stream().map(TagEntity::getValue).collect(Collectors.toSet());
        Set<String> existTags = this.lambdaQuery()
                .select(TagEntity::getKey, TagEntity::getValue)
                .eq(TagEntity::getKnowledgeId, knowledgeId)
                .in(TagEntity::getKey, keys)
                .in(TagEntity::getValue, values)
                .list()
                .stream()
                .map(tag -> tag.getKey() + ":" + tag.getValue())
                .collect(Collectors.toSet());
        Set<String> addTags = new HashSet<>();
        List<TagEntity> saveTags = tags.stream()
                .filter(tag -> !existTags.contains(tag.getKey() + ":" + tag.getValue()) && addTags.add(tag.getKey() + ":" + tag.getValue()))
                .peek(tag -> tag.setKnowledgeId(knowledgeId))
                .toList();
        if (saveTags.isEmpty()) {
            return true;
        }
        return this.saveBatch(saveTags);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importTags(String knowledgeId, MultipartFile file) {
        List<TagEntity> tags = parseTagFile(file);
        addTags(knowledgeId, tags);
    }

    private List<TagEntity> parseTagFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException("文件不能为空");
        }
        String fileName = file.getOriginalFilename();
        int dotIndex = fileName == null ? -1 : fileName.lastIndexOf('.');
        String extension = dotIndex < 0 ? "" : fileName.substring(dotIndex).toLowerCase(Locale.ROOT);
        if (!".xls".equals(extension) && !".xlsx".equals(extension)) {
            throw new ApiException("仅支持上传 XLS、XLSX 格式的文件");
        }

        List<TagEntity> tags = new ArrayList<>();
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        try (InputStream inputStream = file.getInputStream();
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                parseTagSheet(sheet, formatter, tags);
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("文件无法读取，请上传有效的 XLS 或 XLSX 文件");
        }
        if (tags.isEmpty()) {
            throw new ApiException("文件中没有可导入的标签");
        }
        return tags;
    }

    private void parseTagSheet(Sheet sheet, DataFormatter formatter, List<TagEntity> tags) {
        String sheetName = sheet.getSheetName();
        Row headerRow = sheet.getRow(0);
        List<String> headers = readRowValues(headerRow, formatter);
        while (!headers.isEmpty() && headers.get(headers.size() - 1).isEmpty()) {
            headers.remove(headers.size() - 1);
        }
        if (headers.isEmpty() && !hasAnyData(sheet, formatter)) {
            return;
        }
        if (!List.of("标签", "标签值").equals(headers)) {
            throw new ApiException("工作表“" + sheetName + "”的表头必须为“标签、标签值”，请使用标签模板");
        }

        for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            List<String> values = readRowValues(sheet.getRow(rowIndex), formatter);
            if (values.stream().allMatch(String::isEmpty)) {
                continue;
            }
            if (values.size() > 2 && values.subList(2, values.size()).stream().anyMatch(value -> !value.isEmpty())) {
                throw new ApiException("工作表“" + sheetName + "”第 " + (rowIndex + 1) + " 行只能包含标签和标签值");
            }
            while (values.size() < 2) {
                values.add("");
            }
            String key = values.get(0);
            String value = values.get(1);
            List<String> errors = validateTag(key, value);
            if (!errors.isEmpty()) {
                throw new ApiException("工作表“" + sheetName + "”第 " + (rowIndex + 1) + " 行：" + String.join("；", errors));
            }
            TagEntity tag = new TagEntity();
            tag.setKey(key);
            tag.setValue(value);
            tags.add(tag);
        }
    }

    private List<String> validateTag(String key, String value) {
        List<String> errors = new ArrayList<>();
        if (key.isEmpty()) {
            errors.add("标签：该字段不能为空");
        } else if (key.length() > 64) {
            errors.add("标签：最多 64 个字符");
        }
        if (value.isEmpty()) {
            errors.add("标签值：该字段不能为空");
        } else if (value.length() > 128) {
            errors.add("标签值：最多 128 个字符");
        }
        return errors;
    }

    private List<String> readRowValues(Row row, DataFormatter formatter) {
        List<String> values = new ArrayList<>();
        if (row == null) {
            return values;
        }
        for (int i = 0; i < row.getLastCellNum(); i++) {
            Cell cell = row.getCell(i);
            values.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
        }
        return values;
    }

    private boolean hasAnyData(Sheet sheet, DataFormatter formatter) {
        for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            List<String> values = readRowValues(sheet.getRow(rowIndex), formatter);
            if (values.stream().anyMatch(value -> !value.isEmpty())) {
                return true;
            }
        }
        return false;
    }
}
