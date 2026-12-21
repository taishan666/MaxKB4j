package com.maxkb4j.knowledge.vo;

import com.maxkb4j.knowledge.dto.DocumentProcessDTO;
import com.maxkb4j.knowledge.dto.ParagraphSimple;
import lombok.Data;

import java.util.List;

/**
 * 图片预览结果，对应 Python 的 ImagePreviewResultSerializer
 */
@Data
public class ImagePreviewVO {

    private String name;

    private String sourceFileId;

    private String resourceType;

    private List<ParagraphSimple> content;

    private DocumentProcessDTO.DocStrategy docStrategy;
}
