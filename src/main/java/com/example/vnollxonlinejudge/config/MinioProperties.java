package com.example.vnollxonlinejudge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * MinIO 多端点配置。
 *
 * <p>列表中的第一个端点为"主端点"：
 * <ul>
 *   <li>读取与写入都走配置的端点（题目测试数据 zip、checker.cpp 双写到所有端点）</li>
 *   <li>返回给浏览器的头像/图片 URL 使用 {@code public-url}，未配置时回退主端点 URL</li>
 * </ul>
 *
 * <pre>
 * minio:
 *   endpoints:
 *     - url: http://minio-a:9000
 *       access-key: xxx
 *       secret-key: yyy
 *     - url: http://minio-b:9000
 *       access-key: xxx
 *       secret-key: yyy
 * </pre>
 */
@Configuration
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    private List<Endpoint> endpoints = new ArrayList<>();
    /** 浏览器访问对象用的基础 URL（不配置时回退主端点 URL）。 */
    private String publicUrl;

    public List<Endpoint> getEndpoints() { return endpoints; }
    public void setEndpoints(List<Endpoint> endpoints) { this.endpoints = endpoints; }

    public String getPublicUrl() { return publicUrl; }
    public void setPublicUrl(String publicUrl) { this.publicUrl = publicUrl; }

    public Endpoint primary() {
        if (endpoints == null || endpoints.isEmpty()) {
            throw new IllegalStateException("未配置 MinIO 端点：请在 application.yml 中配置 minio.endpoints[]");
        }
        return endpoints.get(0);
    }

    /** 生成浏览器可访问的对象 URL 时使用；未配置 public-url 时回退主端点。 */
    public String publicBaseUrl() {
        if (publicUrl != null && !publicUrl.isBlank()) {
            String value = publicUrl.trim();
            return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
        }
        return primary().getUrl();
    }

    public static class Endpoint {
        private String url;
        private String accessKey;
        private String secretKey;

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getAccessKey() { return accessKey; }
        public void setAccessKey(String accessKey) { this.accessKey = accessKey; }
        public String getSecretKey() { return secretKey; }
        public void setSecretKey(String secretKey) { this.secretKey = secretKey; }
    }
}
