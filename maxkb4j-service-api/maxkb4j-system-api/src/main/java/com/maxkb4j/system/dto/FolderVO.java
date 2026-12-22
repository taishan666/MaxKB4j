package com.maxkb4j.system.dto;

import com.maxkb4j.common.constant.AppConst;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class FolderVO {
    private String id;
    private String name;
    private String parentId;
    private String workspaceId;
    private Date createTime;
    private Date updateTime;
    private List<FolderVO> children;

    public FolderVO(String id, String name) {
        this.id = id;
        this.name = name;
        this.parentId = null;
        this.workspaceId = AppConst.DEFAULT_ID;
        this.children = List.of();
    }
}
