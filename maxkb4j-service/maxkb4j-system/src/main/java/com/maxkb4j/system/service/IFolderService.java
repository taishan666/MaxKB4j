package com.maxkb4j.system.service;

import com.maxkb4j.system.dto.FolderVO;

import java.util.List;

public interface IFolderService extends IFolderApi{
    Boolean addFolder(String source, FolderVO folder);

    Boolean updateFolder(String source, String id, FolderVO folder);

    Boolean deleteFolder(String id);

    List<FolderVO> tree(String source);
}
