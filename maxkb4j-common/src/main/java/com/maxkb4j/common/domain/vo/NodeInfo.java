package com.maxkb4j.common.domain.vo;

import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class NodeInfo {
    private String id;
    private String name;
    private String status;
}
