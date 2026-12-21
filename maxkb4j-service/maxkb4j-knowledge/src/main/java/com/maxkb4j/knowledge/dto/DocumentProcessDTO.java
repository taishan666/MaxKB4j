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

    /**
     * 文档处理策略
     */
    @Data
    public static class DocStrategy {

        private Split split;

        private Visual visual;

        private Index index;
    }

    /**
     * 切分策略
     */
    @Data
    public static class Split {

        /**
         * 切分模式，如 smart
         */
        private String mode;

        /**
         * 段落最大长度
         */
        private Integer limit;

        /**
         * 子段落长度
         */
        private Integer childLength;

        /**
         * 是否自动清洗文本
         */
        private Boolean autoClean;

        /**
         * 自定义切分标识
         */
        private List<String> patterns;
    }

    /**
     * 图片处理策略
     */
    @Data
    public static class Visual {

        private Boolean enabled;

        /**
         * 处理方式，如 model
         */
        private String strategy;

        private String modelId;

        private String toolId;
    }

    /**
     * 索引策略
     */
    @Data
    public static class Index {

        /**
         * 标题是否作为问题
         */
        private Boolean titleAsQuestion;
    }
}
