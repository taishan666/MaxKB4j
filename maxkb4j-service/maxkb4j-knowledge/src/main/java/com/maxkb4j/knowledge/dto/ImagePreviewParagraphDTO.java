package com.maxkb4j.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 图片预览中的可编辑段落
 */
@Data
public class ImagePreviewParagraphDTO {

    private String title;

    @NotBlank(message = "段落内容不能为空")
    private String content;

    private List<String> problemList;

    private Boolean isActive;
}
