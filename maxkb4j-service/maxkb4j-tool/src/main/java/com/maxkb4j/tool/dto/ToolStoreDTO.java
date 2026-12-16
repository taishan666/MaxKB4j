package com.maxkb4j.tool.dto;

import lombok.Data;

/**
 * 工具创建/更新入参：仅包含客户端可提供的字段；
 * userId / scope / isActive / toolType 等由服务端按场景强制设置。
 *
 * @author tarzan
 */
@Data
public class ToolStoreDTO {

    private String downloadCallbackUrl;

    private String downloadUrl;

    private String folderId;

    private String label;

    private String icon;

    private String name;


}
