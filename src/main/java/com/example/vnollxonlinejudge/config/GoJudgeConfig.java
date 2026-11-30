package com.example.vnollxonlinejudge.config;

import com.example.vnollxonlinejudge.judge.GoJudgeRouter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * go-judge 评测配置。
 *
 * <pre>
 * go-judge:
 *   endpoints:
 *     - url: http://judge-a:5050
 *       capacity: 8
 *     - url: http://judge-b:5050
 *       capacity: 2
 *   default-capacity: 2
 *   data-root: /data/judge-cache
 *   minio-bucket: problem
 *   minio-prefix: ""
 *   http-timeout-seconds: 60
 *   preload-all-on-startup: false
 *   default-float-tolerance: 0.0001
 * </pre>
 */
@Configuration
@ConfigurationProperties(prefix = "go-judge")
public class GoJudgeConfig {

    private List<EndpointConfig> endpoints = new ArrayList<>();
    private int defaultCapacity = 2;
    private String dataRoot = "./judge-data";
    private String minioBucket = "problem";
    private String minioPrefix = "";
    private int httpTimeoutSeconds = 60;
    private boolean preloadAllOnStartup = false;
    private double defaultFloatTolerance = 1e-4;

    public static class EndpointConfig {
        private String url;
        private Integer capacity;

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public Integer getCapacity() { return capacity; }
        public void setCapacity(Integer capacity) { this.capacity = capacity; }
    }

    public List<EndpointConfig> getEndpoints() { return endpoints; }
    public void setEndpoints(List<EndpointConfig> endpoints) { this.endpoints = endpoints; }
    public int getDefaultCapacity() { return defaultCapacity; }
    public void setDefaultCapacity(int defaultCapacity) { this.defaultCapacity = defaultCapacity; }
    public String getDataRoot() { return dataRoot; }
    public void setDataRoot(String dataRoot) { this.dataRoot = dataRoot; }
    public String getMinioBucket() { return minioBucket; }
    public void setMinioBucket(String minioBucket) { this.minioBucket = minioBucket; }
    public String getMinioPrefix() { return minioPrefix; }
    public void setMinioPrefix(String minioPrefix) { this.minioPrefix = minioPrefix; }
    public int getHttpTimeoutSeconds() { return httpTimeoutSeconds; }
    public void setHttpTimeoutSeconds(int httpTimeoutSeconds) { this.httpTimeoutSeconds = httpTimeoutSeconds; }
    public boolean isPreloadAllOnStartup() { return preloadAllOnStartup; }
    public void setPreloadAllOnStartup(boolean preloadAllOnStartup) { this.preloadAllOnStartup = preloadAllOnStartup; }
    public double getDefaultFloatTolerance() { return defaultFloatTolerance; }
    public void setDefaultFloatTolerance(double defaultFloatTolerance) { this.defaultFloatTolerance = defaultFloatTolerance; }

    @Bean
    public GoJudgeRouter goJudgeRouter() {
        List<GoJudgeRouter.Endpoint> list = new ArrayList<>();
        for (EndpointConfig ec : endpoints) {
            if (ec.getUrl() == null || ec.getUrl().isBlank()) continue;
            int cap = ec.getCapacity() != null ? ec.getCapacity() : defaultCapacity;
            list.add(new GoJudgeRouter.Endpoint(ec.getUrl(), cap));
        }
        if (list.isEmpty()) {
            throw new IllegalStateException(
                    "未配置 go-judge 端点：请在 application.yml 中配置 go-judge.endpoints[]");
        }
        return new GoJudgeRouter(list);
    }

    /**
     * go-judge 专用 RestTemplate：编译/运行可能持续数十秒，不能复用默认 30s socket 超时的客户端。
     */
    @Bean(name = "goJudgeRestTemplate")
    public RestTemplate goJudgeRestTemplate() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(Math.max(1, httpTimeoutSeconds)));
        return new RestTemplate(factory);
    }
}
