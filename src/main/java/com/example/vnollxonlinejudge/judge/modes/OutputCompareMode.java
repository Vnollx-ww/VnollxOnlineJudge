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
 * 标准 / 浮点模式共用的测试点循环骨架：分块提交测试点并按顺序比对。
 *
 * <ul>
 *   <li>ACM 普通提交：遇到第一个失败点立即结束，后续批次不再执行，省下失败提交的 CPU。</li>
 *   <li>OI 赛后结算（countAllTests）：分块执行但跑完全部测试点，按通过的测试点累计计分，
 *       状态取第一个失败点的结果用于展示。</li>
 * </ul>
 *
 * <p>go-judge 与后端在同一内网，分块多出来的 HTTP 往返代价可以忽略。</p>
 */
public abstract class OutputCompareMode implements JudgeMode {

    /** 首批测试点数量：多数错误提交会在前几个点失败，先跑一小批尽早止损。 */
    private static final int FIRST_CHUNK_SIZE = 5;
    /** 首批全部通过后，后续每批执行的测试点数量。 */
    private static final int NEXT_CHUNK_SIZE = 10;

    protected abstract boolean matches(String expected, String actual, double tolerance);

    @Override
    public RunResult evaluate(JudgeContext context, RunResult result) {
        List<TestCase> cases = context.cases();
        boolean countAll = context.countAllTests();
        int total = cases.size();
        int executed = 0;
        int passCount = 0;
        boolean failed = false;

        while (executed < total) {
            int chunkSize = executed == 0 ? Math.min(FIRST_CHUNK_SIZE, total) : NEXT_CHUNK_SIZE;
            int end = Math.min(executed + chunkSize, total);
            List<TestCase> chunk = cases.subList(executed, end);
            List<String> inputs = new ArrayList<>(chunk.size());
            for (TestCase testCase : chunk) {
                inputs.add(JudgeSupport.readText(testCase.input()));
            }
            List<GoJudgeResult> runs = context.runner().runBatch(
                    context.session(), context.code(), context.artifactId(), inputs,
                    context.cpuLimitNs(), context.memoryLimitBytes());
            if (runs == null || runs.size() != chunk.size()) {
                throw new JudgeException("go-judge 批量运行结果数量不匹配");
            }

            for (int i = 0; i < chunk.size(); i++) {
                TestCase testCase = chunk.get(i);
                String inputText = inputs.get(i);
                GoJudgeResult run = runs.get(i);
                JudgeSupport.accumulate(result, run);

                boolean casePassed = false;
                String rawStatus = run.getStatus() == null ? "" : run.getStatus();
                if (!"Accepted".equals(rawStatus)) {
                    if (!failed) {
                        JudgeStatuses.applyPostProcessing(result, rawStatus,
                                context.timeLimitMs(), context.memoryLimitBytes());
                        result.setFiles(JudgeSupport.filesOf(run));
                        result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                        result.setCaseExpected(JudgeSupport.truncate(
                                OutputComparator.normalizeLineEndings(JudgeSupport.readText(testCase.output())), JudgeSupport.CASE_DETAIL_MAX_CHARS));
                        failed = true;
                    }
                } else {
                    String expected = OutputComparator.normalizeLineEndings(JudgeSupport.readText(testCase.output()));
                    String actual = OutputComparator.normalizeLineEndings(run.stdout());
                    if (matches(expected, actual, context.floatTolerance())) {
                        casePassed = true;
                    } else if (!failed) {
                        result.setStatus(JudgeStatuses.WRONG_ANSWER);
                        RunResult.Files files = new RunResult.Files();
                        files.setStdout(actual);
                        files.setStderr("");
                        result.setFiles(files);
                        result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                        result.setCaseExpected(JudgeSupport.truncate(expected, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                        failed = true;
                    }
                }

                if (casePassed) {
                    passCount++;
                }
                result.setPassCount(passCount);
                // ACM：第一个失败点之后不再继续执行；OI 需要跑完全部测试点才能累计得分
                if (!casePassed && !countAll) {
                    return result;
                }
            }
            executed = end;
        }

        // 全部通过：显式标记 AC，避免 status 为 null 被前端显示为“未知状态”
        if (!failed) {
            result.setStatus(JudgeStatuses.ACCEPTED);
        }
        return result;
    }
}
