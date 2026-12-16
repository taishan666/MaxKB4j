package com.maxkb4j.common.domain.vo;

import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class ContentPosition {
    private String id;
    private Integer index;
    private ChildNode children;
}
