package com.example.vnollxonlinejudge.judge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * go-judge 客户端。一次已提交评测通过 {@link Session} 独占一个端点，
 * 编译与全部测试点运行都落在同一实例，编译产物的 fileId 才有效。
 */
@Component
public class GoJudgeClient {
    private static final Logger logger = LoggerFactory.getLogger(GoJudgeClient.class);

    private final RestTemplate restTemplate;
    private final GoJudgeRouter router;

    public GoJudgeClient(@Qualifier("goJudgeRestTemplate") RestTemplate restTemplate,
                         GoJudgeRouter router) {
        this.restTemplate = restTemplate;
        this.router = router;
    }

    public Session openSession() throws InterruptedException {
        return new Session(restTemplate, router);
    }

    public static final class Session implements AutoCloseable {
        private final RestTemplate restTemplate;
        private final GoJudgeRouter router;
        private final GoJudgeRouter.Endpoint endpoint;

        private Session(RestTemplate restTemplate, GoJudgeRouter router) throws InterruptedException {
            this.restTemplate = restTemplate;
            this.router = router;
            this.endpoint = router.acquire();
        }

        public GoJudgeResult runOne(Map<String, Object> cmd) {
            List<GoJudgeResult> results = run(List.of(cmd));
            return results.get(0);
        }

        public List<GoJudgeResult> run(List<Map<String, Object>> cmds) {
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                ResponseEntity<List<GoJudgeResult>> resp = restTemplate.exchange(
                        endpoint.getRunUrl(),
                        HttpMethod.POST,
                        new HttpEntity<>(Map.of("cmd", cmds), headers),
                        new ParameterizedTypeReference<>() {}
                );
                List<GoJudgeResult> body = resp.getBody();
                if (!resp.getStatusCode().is2xxSuccessful() || body == null || body.isEmpty()) {
                    router.recordFailure(endpoint);
                    throw new JudgeException("go-judge 返回为空");
                }
                router.recordSuccess(endpoint);
                return body;
            } catch (JudgeException e) {
                throw e;
            } catch (Exception e) {
                router.recordFailure(endpoint);
                logger.error("go-judge 调用异常: endpoint={}, message={}", endpoint.getBaseUrl(), e.getMessage(), e);
                throw new JudgeException("go-judge 调用异常: " + e.getMessage(), e);
            }
        }

        /** 回收编译产物；失败不影响评测结果。 */
        public void deleteFile(String fileId) {
            if (fileId == null || fileId.isBlank()) {
                return;
            }
            try {
                restTemplate.delete(endpoint.getBaseUrl() + "/file/" + fileId);
            } catch (Exception e) {
                logger.warn("go-judge 产物回收失败: endpoint={}, fileId={}, message={}",
                        endpoint.getBaseUrl(), fileId, e.getMessage());
            }
        }

        @Override
        public void close() {
            router.release(endpoint);
        }
    }
}
