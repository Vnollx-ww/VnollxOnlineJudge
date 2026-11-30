package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.GoJudgeResult;
import com.example.vnollxonlinejudge.judge.JudgeStatuses;
import com.example.vnollxonlinejudge.judge.JudgeSupport;
import com.example.vnollxonlinejudge.judge.OutputComparator;
import com.example.vnollxonlinejudge.judge.TestCase;
import com.example.vnollxonlinejudge.model.result.RunResult;

/**
 * 标准 / 浮点模式共用的测试点循环骨架：读 .in 跑用户程序，再用子类 comparator 比 stdout。
 */
public abstract class OutputCompareMode implements JudgeMode {

    protected abstract boolean matches(String expected, String actual, double tolerance);

    @Override
    public RunResult evaluate(JudgeContext context, RunResult result) {
        int index = 1;
        for (TestCase testCase : context.cases()) {
            String inputText = JudgeSupport.readText(testCase.input());
            GoJudgeResult run = context.runner().run(
                    context.session(), context.code(), context.artifactId(), inputText,
                    context.cpuLimitNs(), context.memoryLimitBytes());
            JudgeSupport.accumulate(result, run);

            String rawStatus = run.getStatus() == null ? "" : run.getStatus();
            if (!"Accepted".equals(rawStatus)) {
                JudgeStatuses.applyPostProcessing(result, rawStatus,
                        context.timeLimitMs(), context.memoryLimitBytes());
                result.setFiles(JudgeSupport.filesOf(run));
                result.setCaseInput(JudgeSupport.truncate(inputText, 200));
                result.setCaseExpected(JudgeSupport.truncate(
                        OutputComparator.normalizeLineEndings(JudgeSupport.readText(testCase.output())), 400));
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
                result.setCaseInput(JudgeSupport.truncate(inputText, 200));
                result.setCaseExpected(JudgeSupport.truncate(expected, 400));
                return result;
            }

            result.setPassCount(index);
            index++;
        }
        // 所有测试点通过：显式标记 AC，避免 status 为 null 被前端显示为“未知状态”
        result.setStatus(JudgeStatuses.ACCEPTED);
        return result;
    }
}
