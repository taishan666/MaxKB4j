package com.maxkb4j.oss.controller;

import com.maxkb4j.common.api.R;
import com.maxkb4j.oss.service.MongoFileService;
import com.maxkb4j.oss.support.UploadValidator;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * @author tarzan
 * @date 2025-01-21 09:34:51
 */
@RestController
@RequiredArgsConstructor
public class FileController {

    private final MongoFileService ossFileApi;
    private final UploadValidator uploadValidator;


    @PostMapping(value = {
            "/admin/api/oss/file",
            "/chat/api/oss/file"
    })
    public R<String> uploadFile(MultipartFile file) throws IOException {
        uploadValidator.validate(file);
        return R.data(ossFileApi.uploadAndGetFileUrl(file));
    }

    @GetMapping({
            "/admin/oss/file/{fileId:[\\w-]+}",
            "/admin/*/oss/file/{fileId:[\\w-]+}",
            "/admin/*/*/oss/file/{fileId:[\\w-]+}",
            "/admin/*/*/*/oss/file/{fileId:[\\w-]+}",
            "/admin/*/*/*/*/oss/file/{fileId:[\\w-]+}",
            "/admin/*/*/*/*/*/oss/file/{fileId:[\\w-]+}",
            "/admin/*/*/*/*/*/*/oss/file/{fileId:[\\w-]+}",
            "/chat/oss/file/{fileId:[\\w-]+}",
            "/chat/share/oss/file/{fileId:[\\w-]+}",
            "/oss/file/{fileId:[\\w-]+}"})
    public void downloadFile(@PathVariable("fileId") String fileId, HttpServletResponse response) {
        ossFileApi.downloadFile(fileId, response);
    }


}
