package com.example.vnollxonlinejudge.judge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 多 go-judge 节点加权限流路由。
 *
 * <p>每个端点持有 Semaphore，一次评测从编译到所有测试点运行期间独占一个许可，
 * 保证 go-judge 返回的编译产物 fileId 与后续运行落在同一个实例上。
 * 连续失败达到阈值后熔断该端点一段时间。</p>
 */
public class GoJudgeRouter {
    private static final Logger log = LoggerFactory.getLogger(GoJudgeRouter.class);
    private static final int FAILURE_THRESHOLD = 3;
    private static final long OPEN_DURATION_MS = 30_000L;

    public static final class Endpoint {
        private final String baseUrl;
        private final String runUrl;
        private final int capacity;
        private final Semaphore semaphore;
        private final AtomicInteger consecutiveFailures = new AtomicInteger();
        private volatile long openUntilMs = 0L;

        public Endpoint(String baseUrl, int capacity) {
            String normalized = baseUrl.endsWith("/")
                    ? baseUrl.substring(0, baseUrl.length() - 1)
                    : baseUrl;
            this.baseUrl = normalized;
            this.runUrl = normalized + "/run";
            this.capacity = capacity;
            this.semaphore = new Semaphore(capacity, true);
        }

        public String getBaseUrl() { return baseUrl; }
        public String getRunUrl() { return runUrl; }
        public int getCapacity() { return capacity; }
        public int availablePermits() { return semaphore.availablePermits(); }
        public boolean isHealthy() { return openUntilMs <= System.currentTimeMillis(); }
    }

    private final List<Endpoint> endpoints;
    private final ReentrantLock availabilityLock = new ReentrantLock(true);
    private final Condition availability = availabilityLock.newCondition();

    public GoJudgeRouter(List<Endpoint> endpoints) {
        if (endpoints == null || endpoints.isEmpty()) {
            throw new IllegalArgumentException("至少需要配置一个 go-judge 端点");
        }
        List<Endpoint> sorted = new ArrayList<>(endpoints);
        sorted.sort(Comparator.comparingInt(Endpoint::getCapacity).reversed());
        this.endpoints = List.copyOf(sorted);
        for (Endpoint ep : this.endpoints) {
            log.info("注册 go-judge 端点: {} capacity={}", ep.baseUrl, ep.capacity);
        }
    }

    /**
     * 占用一个端点许可。按容量从大到小尝试健康端点；全部不健康时回退占用熔断中的端点；
     * 全部满时阻塞等待任意端点释放。调用方必须在 finally 中调用 release。
     */
    public Endpoint acquire() throws InterruptedException {
        availabilityLock.lock();
        try {
            while (true) {
                for (Endpoint ep : endpoints) {
                    if (ep.isHealthy() && ep.semaphore.tryAcquire()) {
                        return ep;
                    }
                }
                for (Endpoint ep : endpoints) {
                    if (ep.semaphore.tryAcquire()) {
                        log.warn("所有健康 go-judge 端点不可用，回退到熔断端点: {}", ep.baseUrl);
                        return ep;
                    }
                }
                // 有端点释放时会 signal；超时用于重查熔断是否已到期
                availability.await(1, TimeUnit.SECONDS);
            }
        } finally {
            availabilityLock.unlock();
        }
    }

    public void release(Endpoint ep) {
        if (ep == null) {
            return;
        }
        ep.semaphore.release();
        availabilityLock.lock();
        try {
            availability.signalAll();
        } finally {
            availabilityLock.unlock();
        }
    }

    public void recordSuccess(Endpoint ep) {
        if (ep == null) return;
        if (ep.consecutiveFailures.get() != 0 || ep.openUntilMs != 0L) {
            ep.consecutiveFailures.set(0);
            if (ep.openUntilMs != 0L) {
                log.info("go-judge 端点恢复: {}", ep.baseUrl);
                ep.openUntilMs = 0L;
                wakeWaiters();
            }
        }
    }

    public void recordFailure(Endpoint ep) {
        if (ep == null) return;
        int n = ep.consecutiveFailures.incrementAndGet();
        if (n >= FAILURE_THRESHOLD && ep.openUntilMs <= System.currentTimeMillis()) {
            ep.openUntilMs = System.currentTimeMillis() + OPEN_DURATION_MS;
            log.warn("go-judge 端点连续失败 {} 次，熔断 {}ms: {}", n, OPEN_DURATION_MS, ep.baseUrl);
        }
    }

    private void wakeWaiters() {
        availabilityLock.lock();
        try {
            availability.signalAll();
        } finally {
            availabilityLock.unlock();
        }
    }

    public List<Endpoint> getEndpoints() {
        return endpoints;
    }
}
