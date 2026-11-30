package com.example.vnollxonlinejudge.judge;

import com.example.vnollxonlinejudge.model.result.RunResult;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * go-judge 原始状态与平台中文状态的映射，以及 TLE / Signalled 的结果对齐。
 * 与 judge-agent/judge/status.py 保持一致。
 */
public final class JudgeStatuses {
    public static final String ACCEPTED = "答案正确";
    public static final String COMPILE_ERROR = "编译错误";
    public static final String TIME_LIMIT = "时间超出限制";
    public static final String MEMORY_LIMIT = "内存超出限制";
    public static final String WRONG_ANSWER = "答案错误";
    public static final String JUDGE_ERROR = "判题错误";

    private static final Map<String, String> TRANSLATIONS = new LinkedHashMap<>();

    static {
        TRANSLATIONS.put("Accepted", ACCEPTED);
        TRANSLATIONS.put("Time Limit Exceeded", TIME_LIMIT);
        TRANSLATIONS.put("Memory Limit Exceeded", MEMORY_LIMIT);
        TRANSLATIONS.put("Output Limit Exceeded", "输出超出限制");
        TRANSLATIONS.put("Signalled", "运行时错误");
        TRANSLATIONS.put("Runtime Error", "运行时错误");
        TRANSLATIONS.put("Nonzero Exit Status", "运行时错误");
        TRANSLATIONS.put("Dangerous Syscall", "非法系统调用");
        TRANSLATIONS.put("File Error", JUDGE_ERROR);
        TRANSLATIONS.put("Internal Error", JUDGE_ERROR);
        TRANSLATIONS.put("Invalid", JUDGE_ERROR);
        TRANSLATIONS.put("Unknown", JUDGE_ERROR);
    }

    private JudgeStatuses() {}

    public static String translate(String status) {
        if (status == null || status.isEmpty()) {
            return JUDGE_ERROR;
        }
        return TRANSLATIONS.getOrDefault(status, status);
    }

    /** TLE 时把 time/runTime 对齐到时限；Signalled 时把 memory 对齐到内存上限。 */
    public static void applyPostProcessing(RunResult result, String rawStatus,
                                           long timeLimitMs, long memoryLimitBytes) {
        result.setStatus(translate(rawStatus));
        if ("Time Limit Exceeded".equals(rawStatus) || TIME_LIMIT.equals(result.getStatus())) {
            result.setTime(timeLimitMs * 1_000_000L);
            result.setRunTime(timeLimitMs);
        }
        if ("Signalled".equals(rawStatus)) {
            result.setMemory(Math.max(result.getMemory(), memoryLimitBytes / 1_048_576L));
        }
    }
}
