package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.GoJudgeResult;
import com.example.vnollxonlinejudge.judge.JudgeException;
import com.example.vnollxonlinejudge.judge.JudgeStatuses;
import com.example.vnollxonlinejudge.judge.JudgeSupport;
import com.example.vnollxonlinejudge.judge.OutputComparator;
import com.example.vnollxonlinejudge.judge.TestCase;
import com.example.vnollxonlinejudge.model.result.RunResult;

import java.util.ArrayList;
import java.util.List;

/**
 * 标准 / 浮点模式共用的测试点循环骨架：一次批量提交所有测试点，
 * 再按顺序用子类 comparator 比对 stdout，遇到失败点立即结束。
 */
public abstract class OutputCompareMode implements JudgeMode {

    protected abstract boolean matches(String expected, String actual, double tolerance);

    @Override
    public RunResult evaluate(JudgeContext context, RunResult result) {
        List<TestCase> cases = context.cases();
        List<String> inputs = new ArrayList<>(cases.size());
        for (TestCase testCase : cases) {
            inputs.add(JudgeSupport.readText(testCase.input()));
        }
        List<GoJudgeResult> runs = context.runner().runBatch(
                context.session(), context.code(), context.artifactId(), inputs,
                context.cpuLimitNs(), context.memoryLimitBytes());
        if (runs == null || runs.size() != cases.size()) {
            throw new JudgeException("go-judge 批量运行结果数量不匹配");
        }

        for (int i = 0; i < cases.size(); i++) {
            TestCase testCase = cases.get(i);
            String inputText = inputs.get(i);
            GoJudgeResult run = runs.get(i);
            JudgeSupport.accumulate(result, run);

            String rawStatus = run.getStatus() == null ? "" : run.getStatus();
            if (!"Accepted".equals(rawStatus)) {
                JudgeStatuses.applyPostProcessing(result, rawStatus,
                        context.timeLimitMs(), context.memoryLimitBytes());
                result.setFiles(JudgeSupport.filesOf(run));
                result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                result.setCaseExpected(JudgeSupport.truncate(
                        OutputComparator.normalizeLineEndings(JudgeSupport.readText(testCase.output())), JudgeSupport.CASE_DETAIL_MAX_CHARS));
                return result;
            }

            String expected = OutputComparator.normalizeLineEndings(JudgeSupport.readText(testCase.output()));
            String actual = OutputComparator.normalizeLineEndings(run.stdout());
            if (!matches(expected, actual, context.floatTolerance())) {
                result.setStatus(JudgeStatuses.WRONG_ANSWER);
                RunResult.Files files = new RunResult.Files();
                files.setStdout(actual);
                files.setStderr("");
                result.setFiles(files);
                result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                result.setCaseExpected(JudgeSupport.truncate(expected, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                return result;
            }

            result.setPassCount(i + 1);
        }
        // 所有测试点通过：显式标记 AC，避免 status 为 null 被前端显示为“未知状态”
        result.setStatus(JudgeStatuses.ACCEPTED);
        return result;
    }
}
