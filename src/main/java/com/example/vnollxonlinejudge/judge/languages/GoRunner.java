package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class GoRunner extends AbstractLanguageRunner {

    private static final String[] COMPILE_ENV = {
            "PATH=/usr/local/go/bin:/usr/bin:/bin",
            "GOCACHE=/tmp/gocache",
            "HOME=/tmp"
    };
    private static final String[] RUN_ENV = {"PATH=/usr/local/go/bin:/usr/bin:/bin"};

    @Override
    public String name() {
        return "go";
    }

    @Override
    public List<String> aliases() {
        return List.of("golang");
    }

    @Override
    public CompileResult compile(GoJudgeClient.Session session, String code) {
        return compileWithArtifact(session,
                new String[]{"/usr/bin/go", "build", "-o", "main", "main.go"},
                COMPILE_ENV, "main.go", code, "main",
                30_000_000_000L, 80);
    }

    @Override
    public GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                          long cpuLimitNs, long memoryLimitBytes) {
        return runCommandBuilder(new String[]{"main"}, RUN_ENV, "main", artifactId,
                inputText, cpuLimitNs, memoryLimitBytes, 80)
                .build();
    }
}
