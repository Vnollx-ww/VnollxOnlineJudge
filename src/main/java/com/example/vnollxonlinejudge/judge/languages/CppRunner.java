package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CppRunner extends AbstractLanguageRunner {

    @Override
    public String name() {
        return "cpp";
    }

    @Override
    public List<String> aliases() {
        return List.of("c++");
    }

    @Override
    public CompileResult compile(GoJudgeClient.Session session, String code) {
        // -O2 与主流 OJ 保持一致：选手程序运行速度、TLE 判定才具有可比性。
        return compileWithArtifact(session,
                new String[]{"/usr/bin/g++", "-std=gnu++23", "-O2", "-pipe", "a.cc", "-o", "a"},
                DEFAULT_ENV, "a.cc", code, "a", 10_000_000_000L, 50);
    }

    @Override
    public GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                          long cpuLimitNs, long memoryLimitBytes) {
        return runCommandBuilder(new String[]{"a"}, DEFAULT_ENV, "a", artifactId,
                inputText, cpuLimitNs, memoryLimitBytes, 50)
                .stackLimitBytes(memoryLimitBytes)
                .build();
    }
}
