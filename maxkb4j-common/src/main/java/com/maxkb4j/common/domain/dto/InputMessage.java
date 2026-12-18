package com.maxkb4j.common.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class InputMessage {
    @NotNull(message = "内容不能为空")
    private String content;
    @NotBlank(message = "类型不能为空")
    private String type;
}
