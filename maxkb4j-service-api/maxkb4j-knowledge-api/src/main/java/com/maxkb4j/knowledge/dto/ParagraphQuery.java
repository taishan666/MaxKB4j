package com.maxkb4j.knowledge.dto;

import com.maxkb4j.common.domain.dto.OssFile;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ParagraphQuery {
    @NotBlank(message = "查询内容不能为空")
    private String queryText;
    private List<OssFile> imageList;
    private String searchMode;
    /**
     * 上限取 2 以兼容混合检索的综合得分（向量+全文相加可超过 1），与前端阈值上限一致。
     */
    @NotNull(message = "相似度阈值不能为空")
    @DecimalMin(value = "0", message = "相似度阈值不能小于0")
    @DecimalMax(value = "2", message = "相似度阈值不能大于2")
    private Float similarity;
    @NotNull(message = "引用条数不能为空")
    @Min(value = 1, message = "引用条数不能小于1")
    @Max(value = 10000, message = "引用条数不能大于10000")
    private Integer topNumber;


}
