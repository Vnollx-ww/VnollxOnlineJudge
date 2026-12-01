package com.example.vnollxonlinejudge.judge.engine;

import com.example.vnollxonlinejudge.config.GoJudgeConfig;
import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeResult;
import com.example.vnollxonlinejudge.judge.JudgeException;
import com.example.vnollxonlinejudge.judge.JudgeRequest;
import com.example.vnollxonlinejudge.judge.JudgeStatuses;
import com.example.vnollxonlinejudge.judge.JudgeSupport;
import com.example.vnollxonlinejudge.judge.OutputComparator;
import com.example.vnollxonlinejudge.judge.SampleRunRequest;
import com.example.vnollxonlinejudge.judge.TestCase;
import com.example.vnollxonlinejudge.judge.data.JudgeDataService;
import com.example.vnollxonlinejudge.judge.languages.LanguageRegistry;
import com.example.vnollxonlinejudge.judge.languages.LanguageRunner;
import com.example.vnollxonlinejudge.judge.modes.JudgeContext;
import com.example.vnollxonlinejudge.judge.modes.JudgeMode;
import com.example.vnollxonlinejudge.judge.modes.ModeRegistry;
import com.example.vnollxonlinejudge.model.result.RunResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;

/**
 * 评测编排器：选语言策略 + 判题模式，取测试数据，逐测试点调用 go-judge。
 * 与 judge-agent/judge/engine.py 的行为保持一致。
 */
@Service
public class JudgeEngine {
    private static final Logger logger = LoggerFactory.getLogger(JudgeEngine.class);
    private static final long NS_PER_MS = 1_000_000L;
    private static final long BYTES_PER_MB = 1024L * 1024L;

    private final LanguageRegistry languageRegistry;
    private final ModeRegistry modeRegistry;
    private final JudgeDataService dataService;
    private final GoJudgeClient goJudgeClient;
    private final GoJudgeConfig config;

    public JudgeEngine(LanguageRegistry languageRegistry,
                       ModeRegistry modeRegistry,
                       JudgeDataService dataService,
                       GoJudgeClient goJudgeClient,
                       GoJudgeConfig config) {
        this.languageRegistry = languageRegistry;
        this.modeRegistry = modeRegistry;
        this.dataService = dataService;
        this.goJudgeClient = goJudgeClient;
        this.config = config;
    }

    public RunResult runJudge(JudgeRequest request) {
        try {
            JudgeMode mode = modeRegistry.get(request.getJudgeMode());
            Path dataDir = dataService.ensureDataCached(
                    require(request.getProblemId(), "problemId"),
                    request.getDataVersion());
            List<TestCase> cases = dataService.listCases(dataDir, mode.requireOutput());
            if (cases.isEmpty()) {
                return errorResult("no test cases found");
            }

            LanguageRunner runner = languageRegistry.get(request.getLanguage());
            long timeLimitMs = require(request.getTimeLimit(), "timeLimit");
            long memoryLimitMb = require(request.getMemoryLimit(), "memoryLimit");

            RunResult result = JudgeSupport.emptyResult();
            result.setTestCount(cases.size());

            try (GoJudgeClient.Session session = goJudgeClient.openSession()) {
                CompileResult compile = runner.compile(session, request.getCode());
                if (!compile.ok()) {
                    return compileErrorResult(compile);
                }
                String artifactId = compile.artifactId();
                try {
                    JudgeContext context = new JudgeContext(
                            session, runner, request.getCode(), artifactId, cases,
                            timeLimitMs * NS_PER_MS, memoryLimitMb * BYTES_PER_MB, timeLimitMs,
                            request.getFloatTolerance() != null
                                    ? request.getFloatTolerance()
                                    : config.getDefaultFloatTolerance(),
                            request.getCheckerFile(), dataService, request.isCountAllTests());
                    return mode.evaluate(context, result);
                } finally {
                    session.deleteFile(artifactId);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return errorResult("评测被中断");
        } catch (Exception e) {
            logger.error("评测异常: problemId={}, language={}, message={}",
                    request.getProblemId(), request.getLanguage(), e.getMessage(), e);
            return errorResult("评测服务内部异常: " + e.getMessage());
        }
    }

    public RunResult runSample(SampleRunRequest request) {
        try {
            LanguageRunner runner = languageRegistry.get(request.getLanguage());
            long timeLimitMs = require(request.getTimeLimit(), "timeLimit");
            long memoryLimitMb = require(request.getMemoryLimit(), "memoryLimit");
            long cpuLimitNs = timeLimitMs * NS_PER_MS;
            long memoryLimitBytes = memoryLimitMb * BYTES_PER_MB;

            try (GoJudgeClient.Session session = goJudgeClient.openSession()) {
                CompileResult compile = runner.compile(session, request.getCode());
                if (!compile.ok()) {
                    return compileErrorResult(compile);
                }
                String artifactId = compile.artifactId();
                try {
                    return evaluateSample(session, runner, request, artifactId,
                            cpuLimitNs, memoryLimitBytes, timeLimitMs);
                } finally {
                    session.deleteFile(artifactId);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return errorResult("评测被中断");
        } catch (Exception e) {
            logger.error("样例运行异常: language={}, message={}", request.getLanguage(), e.getMessage(), e);
            return errorResult("评测服务内部异常: " + e.getMessage());
        }
    }

    private RunResult evaluateSample(GoJudgeClient.Session session, LanguageRunner runner,
                                     SampleRunRequest request, String artifactId,
                                     long cpuLimitNs, long memoryLimitBytes, long timeLimitMs) {
        RunResult result = JudgeSupport.emptyResult();
        result.setTestCount(1);

        String inputText = OutputComparator.normalizeLineEndings(
                request.getInputExample() == null ? "" : request.getInputExample());
        GoJudgeResult run = runner.run(session, request.getCode(), artifactId,
                inputText, cpuLimitNs, memoryLimitBytes);
        JudgeSupport.accumulate(result, run);

        String rawStatus = run.getStatus() == null ? "" : run.getStatus();
        if (!"Accepted".equals(rawStatus)) {
            JudgeStatuses.applyPostProcessing(result, rawStatus, timeLimitMs, memoryLimitBytes);
            result.setFiles(JudgeSupport.filesOf(run));
            result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
            if (request.getOutputExample() != null) {
                result.setCaseExpected(JudgeSupport.truncate(
                        OutputComparator.normalizeLineEndings(request.getOutputExample()), JudgeSupport.CASE_DETAIL_MAX_CHARS));
            }
            return result;
        }

        // 样例运行成功：先标记为答案正确，后续只有输出比对失败才会改写状态
        result.setStatus(JudgeStatuses.ACCEPTED);

        String actual = OutputComparator.normalizeLineEndings(run.stdout());
        result.getFiles().setStdout(actual);
        result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));

        if (request.getOutputExample() == null || request.getOutputExample().isEmpty()) {
            result.setPassCount(1);
            return result;
        }

        String expected = OutputComparator.normalizeLineEndings(request.getOutputExample());
        result.setCaseExpected(JudgeSupport.truncate(expected, JudgeSupport.CASE_DETAIL_MAX_CHARS));
        double tolerance = request.getFloatTolerance() != null
                ? request.getFloatTolerance()
                : config.getDefaultFloatTolerance();
        boolean matched = "float".equalsIgnoreCase(request.getJudgeMode())
                ? OutputComparator.equalsWithFloatTolerance(expected, actual, tolerance)
                : OutputComparator.equalsIgnoringWhitespace(expected, actual);
        if (!matched) {
            result.setStatus(JudgeStatuses.WRONG_ANSWER);
            return result;
        }
        result.setPassCount(1);
        return result;
    }

    private static RunResult compileErrorResult(CompileResult compile) {
        RunResult result = JudgeSupport.emptyResult();
        result.setStatus(compile.status());
        result.getFiles().setStderr(compile.stderr());
        return result;
    }

    private static RunResult errorResult(String message) {
        RunResult result = JudgeSupport.emptyResult();
        result.setStatus(JudgeStatuses.JUDGE_ERROR);
        result.setExitStatus(1);
        result.getFiles().setStderr(message);
        return result;
    }

    private static <T> T require(T value, String name) {
        if (value == null) {
            throw new JudgeException("缺少必要参数: " + name);
        }
        return value;
    }
}
