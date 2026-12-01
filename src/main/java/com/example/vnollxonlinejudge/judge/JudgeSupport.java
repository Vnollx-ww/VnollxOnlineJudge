package com.example.vnollxonlinejudge.judge;

import com.example.vnollxonlinejudge.model.result.RunResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 评测流程公共工具。 */
public final class JudgeSupport {

    /**
     * 失败用例详情（输入 / 期望输出 / 程序实际输出）随 WebSocket 下发时的最大字符数。
     * 取足够大的值以便用户对照调试，同时避免超大测试数据拖垮 WebSocket 与前端渲染。
     */
    public static final int CASE_DETAIL_MAX_CHARS = 8192;

    private JudgeSupport() {}

    public static RunResult emptyResult() {
        RunResult result = new RunResult();
        result.setTime(0L);
        result.setRunTime(0L);
        result.setMemory(0L);
        result.setPassCount(0);
        result.setTestCount(0);
        RunResult.Files files = new RunResult.Files();
        files.setStdout("");
        files.setStderr("");
        result.setFiles(files);
        return result;
    }

    public static String readText(Path path) {
        try {
            // 与 Python 的 read_text(errors="replace") 对齐：非法字节替换为 U+FFFD 而非抛异常
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new JudgeException("读取测试数据失败: " + path, e);
        }
    }

    /** 累加耗时和内存（取所有测试点最大值），并把 ns → ms、bytes → MB。 */
    public static void accumulate(RunResult result, GoJudgeResult run) {
        long timeNs = run.getTime() == null ? 0L : run.getTime();
        long memoryBytes = run.getMemory() == null ? 0L : run.getMemory();
        result.setTime(Math.max(result.getTime(), timeNs));
        result.setRunTime(Math.max(result.getRunTime(), timeNs / 1_000_000L));
        result.setMemory(Math.max(result.getMemory(), memoryBytes / 1_048_576L));
    }

    public static RunResult.Files filesOf(GoJudgeResult run) {
        RunResult.Files files = new RunResult.Files();
        files.setStdout(run.stdout());
        String stderr = run.stderr();
        files.setStderr(stderr == null ? "" : stderr);
        return files;
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...";
    }
}
