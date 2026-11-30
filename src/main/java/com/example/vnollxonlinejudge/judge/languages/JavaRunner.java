package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import org.springframework.stereotype.Component;

@Component
public class JavaRunner extends AbstractLanguageRunner {

    private static final long MIN_HEAP_BYTES = 8L * MB;
    /** 题面 Java 内存上限不超过 256MB（与题库配置一致）。 */
    private static final long MAX_PROBLEM_BYTES = 256L * MB;
    private static final int COMPILE_JVM_MAX_HEAP_MB = 320;

    @Override
    public String name() {
        return "java";
    }

    @Override
    public CompileResult compile(GoJudgeClient.Session session, String code) {
        return compileWithArtifact(session,
                new String[]{
                        "/usr/bin/javac",
                        "-J-Xmx" + COMPILE_JVM_MAX_HEAP_MB + "m",
                        "-J-Xms8m",
                        "-J-XX:+UseSerialGC",
                        "Main.java"
                },
                DEFAULT_ENV, "Main.java", code, "Main.class",
                30_000_000_000L, 50);
    }

    @Override
    public GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                          long cpuLimitNs, long memoryLimitBytes) {
        String[] args = new String[]{
                "/usr/bin/java",
                "-Xms8m",
                "-Xmx" + (javaHeapMaxBytes(memoryLimitBytes) / MB) + "m",
                "-XX:MaxMetaspaceSize=" + metaspaceMb(memoryLimitBytes) + "m",
                "-XX:+UseSerialGC",
                "-Djava.security.policy=",
                "Main"
        };
        return runCommandBuilder(args, DEFAULT_ENV, "Main.class", artifactId,
                inputText, cpuLimitNs, memoryLimitBytes, 50)
                .build();
    }

    private static long effectiveMemoryLimitBytes(long memoryLimitBytes) {
        if (memoryLimitBytes <= 0) {
            return MAX_PROBLEM_BYTES;
        }
        return Math.min(memoryLimitBytes, MAX_PROBLEM_BYTES);
    }

    /**
     * 在 go-judge 的 cgroup 内存上限内为堆外预留空间，避免默认 JVM 启发式在受限 cgroup 下
     * 申请过大堆导致 os::commit_memory 失败。
     */
    private static long javaHeapMaxBytes(long memoryLimitBytes) {
        long limit = effectiveMemoryLimitBytes(memoryLimitBytes);
        long reserve = Math.max(40L * MB, Math.min(64L * MB, limit / 4 + 28L * MB));
        reserve = Math.min(reserve, limit - MIN_HEAP_BYTES);
        return Math.max(MIN_HEAP_BYTES, limit - reserve);
    }

    private static long metaspaceMb(long memoryLimitBytes) {
        long limitMb = Math.max(1L, effectiveMemoryLimitBytes(memoryLimitBytes) / MB);
        return Math.max(16L, Math.min(48L, 12L + limitMb / 4));
    }
}
