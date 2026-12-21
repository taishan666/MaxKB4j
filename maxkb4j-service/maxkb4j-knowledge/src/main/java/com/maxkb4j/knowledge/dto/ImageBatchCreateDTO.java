package com.maxkb4j.knowledge.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 图片文档批量创建请求参数
 */
@Data
public class ImageBatchCreateDTO {

    @NotEmpty(message = "文件ID列表不能为空")
    private List<String> fileIdList;

    private DocumentProcessDTO.DocStrategy docStrategy;

    /**
     * 可选：编辑后的预览内容。一旦提供，其键必须与 fileIdList 完全一致。
     */
    private List<ImagePreviewImportDraft> previewList;
}
