package com.maxkb4j.tool.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.maxkb4j.common.annotation.SaCheckPerm;
import com.maxkb4j.common.api.R;
import com.maxkb4j.common.constant.AppConst;
import com.maxkb4j.common.enums.PermissionEnum;
import com.maxkb4j.common.util.IoUtil;
import com.maxkb4j.common.util.JarUtil;
import com.maxkb4j.tool.consts.ToolConstants;
import com.maxkb4j.tool.entity.ToolEntity;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author tarzan
 * @date 2024-12-31 17:33:32
 */
@RestController
@RequestMapping(AppConst.ADMIN_API)
public class ToolStoreController {

    @SaCheckPerm(PermissionEnum.TOOL_READ)
    @GetMapping("/workspace/store/tool")
    public R<JSONObject> store(String name) throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        JSONObject result = JSON.parseObject(IoUtil.readToString(resolver.getResource("templates/maxkb.json").getInputStream()));

        Map<String, JSONObject> storeApps = new HashMap<>();
        JSONArray appStoreApps = result.getJSONArray("apps");
        if (appStoreApps != null) {
            for (int i = 0; i < appStoreApps.size(); i++) {
                JSONObject app = appStoreApps.getJSONObject(i);
                if (app != null && StringUtils.isNotBlank(app.getString("name"))) {
                    storeApps.put(app.getString("name"), app);
                }
            }
        }

        List<JSONObject> tools = new ArrayList<>();
        Resource[] resources = resolver.getResources("classpath:templates/tool/*/*" + ToolConstants.FileType.TOOL_EXTENSION);
        for (Resource resource : resources) {
            String filename = resource.getFilename();
            if (Objects.requireNonNull(filename).endsWith(ToolConstants.FileType.TOOL_EXTENSION)) {
                String parentDirName = JarUtil.getParentDirName(resource);
                ToolEntity tool = JSONObject.parseObject(IoUtil.readToString(resource.getInputStream()), ToolEntity.class);
                if (tool == null) {
                    continue;
                }
                tool.setLabel(parentDirName);
                if (StringUtils.isBlank(tool.getVersion())) {
                    tool.setVersion(ToolConstants.Defaults.DEFAULT_VERSION);
                }

                JSONObject item = JSON.parseObject(JSON.toJSONString(tool));
                JSONObject metadata = storeApps.get(tool.getName());
                if (metadata != null) {
                    item.put("readMe", StringUtils.defaultIfBlank(item.getString("readMe"), metadata.getString("readMe")));
                    item.put("icon", StringUtils.defaultIfBlank(item.getString("icon"), metadata.getString("icon")));
                    item.put("description", StringUtils.defaultIfBlank(item.getString("description"), metadata.getString("description")));
                    if (metadata.getJSONArray("tags") != null) {
                        item.put("tags", metadata.getJSONArray("tags"));
                    }
                }
                item.put("description", StringUtils.defaultIfBlank(item.getString("description"), tool.getDesc()));
                item.put("downloadUrl", parentDirName + "/" + filename);
                Resource readmeResource = resolver.getResource("templates/tool/" + parentDirName + "/readme.md");
                if (readmeResource.exists()) {
                    item.put("readMe", IoUtil.readToString(readmeResource.getInputStream()));
                }
                tools.add(item);
            }
        }
        if (StringUtils.isNotBlank(name)) {
            // 模板 JSON 可能缺 name 字段，过滤时空值不参与匹配而非 NPE
            tools = tools.stream()
                    .filter(tool -> StringUtils.defaultString(tool.getString("name")).contains(name))
                    .collect(Collectors.toList());
        }
        result.put("apps", tools);
        return R.data(result);
    }


}