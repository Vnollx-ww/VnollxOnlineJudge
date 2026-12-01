package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.TestCase;
import com.example.vnollxonlinejudge.judge.data.JudgeDataService;
import com.example.vnollxonlinejudge.judge.languages.LanguageRunner;

import java.util.List;

/** 一次评测所需的运行时上下文，由 JudgeEngine 构造后传给 JudgeMode。 */
public record JudgeContext(
        GoJudgeClient.Session session,
        LanguageRunner runner,
        String code,
        String artifactId,
        List<TestCase> cases,
        long cpuLimitNs,
        long memoryLimitBytes,
        long timeLimitMs,
        double floatTolerance,
        String checkerFile,
        JudgeDataService dataService,
        boolean countAllTests
) {
}
