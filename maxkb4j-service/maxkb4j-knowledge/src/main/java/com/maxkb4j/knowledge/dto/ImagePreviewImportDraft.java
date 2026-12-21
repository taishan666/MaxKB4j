package com.maxkb4j.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 图片预览编辑草稿：sourceFileId 对应预览接口返回的 sourceFileId
 */
@Data
public class ImagePreviewImportDraft {

    @NotBlank(message = "文件ID不能为空")
    private String sourceFileId;

    @NotEmpty(message = "段落内容不能为空")
    private List<ImagePreviewParagraphDTO> content;
}
