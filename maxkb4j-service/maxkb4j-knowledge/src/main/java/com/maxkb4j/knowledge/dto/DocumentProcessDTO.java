package com.maxkb4j.knowledge.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 根据已上传的文件 ID 切分文档（预览）的请求参数
 */
@Data
public class DocumentProcessDTO {

    @NotEmpty(message = "文件ID列表不能为空")
    private List<String> fileIdList;

    private DocStrategy docStrategy;
}
