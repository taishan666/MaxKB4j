package com.maxkb4j.application.service;

import com.maxkb4j.application.dto.ApplicationSimple;
import com.maxkb4j.application.vo.ApplicationProfileVO;
import com.maxkb4j.application.vo.ApplicationVO;

import java.util.List;
import java.util.Map;

public interface IApplicationApi {

    ApplicationProfileVO appProfile(String appId);

    ApplicationSimple getAppSimpleById(String appId);

    ApplicationVO getDtoById(String id);

    List<ApplicationVO> listDtoByIds(List<String> ids);

    List<Map<String, Object>> listMapsByIds(List<String> ids);
}
