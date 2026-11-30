package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class JavaScriptRunner extends AbstractLanguageRunner {

    @Override
    public String name() {
        return "javascript";
    }

    @Override
    public List<String> aliases() {
        return List.of("node", "nodejs", "js");
    }

    @Override
    public CompileResult compile(GoJudgeClient.Session session, String code) {
        return CompileResult.success(null);
    }

    @Override
    public GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                          long cpuLimitNs, long memoryLimitBytes) {
        return GoJudgeCommand.builder()
                .args("/usr/bin/node", "main.js")
                .env(DEFAULT_ENV)
                .stdin(inputText)
                .cpuLimitNs(cpuLimitNs)
                .memoryLimitBytes(memoryLimitBytes)
                .procLimit(50)
                .copyInContent("main.js", code)
                .copyOut("stdout", "stderr")
                .stdoutMax(RUN_STDOUT_MAX)
                .stderrMax(RUN_STDERR_MAX)
                .build();
    }
}
