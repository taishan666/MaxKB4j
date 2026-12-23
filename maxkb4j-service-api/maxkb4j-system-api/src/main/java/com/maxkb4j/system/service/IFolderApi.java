package com.maxkb4j.system.service;

import com.maxkb4j.system.vo.FolderVO;

import java.util.List;

public interface IFolderApi {

    List<FolderVO> listBySource(String source);
}
