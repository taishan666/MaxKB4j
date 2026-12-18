package com.maxkb4j.common.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Builder
@Data
public class InputMessage {
    @NotBlank(message = "类型不能为空")
    private String type;
    @NotNull(message = "内容不能为空")
    private String content;
    @Schema(description = "音频列表")
    private List<OssFile> audioList;
    @Schema(description = "文档列表")
    private List<OssFile> documentList;
    @Schema(description = "图片列表")
    private List<OssFile> imageList;
    @Schema(description = "其他列表")
    private List<OssFile> otherList;
}
