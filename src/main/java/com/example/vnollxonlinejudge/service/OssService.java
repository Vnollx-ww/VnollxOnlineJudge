package com.example.vnollxonlinejudge.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface OssService {
    void uploadFile(String fileUrl, MultipartFile testCaseFile)throws IOException ;
    void deleteFile(String fileUrl) throws IOException;
    String uploadAvatar(MultipartFile avatar,Long userId) throws IOException;
    /** 上传图片到 avatar 桶，按 prefix 存放，返回可访问 URL */
    String uploadImage(MultipartFile file, String prefix) throws IOException;
}
