package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import org.springframework.stereotype.Component;

@Component
public class PythonRunner extends AbstractLanguageRunner {

    @Override
    public String name() {
        return "python";
    }

    @Override
    public CompileResult compile(GoJudgeClient.Session session, String code) {
        return CompileResult.success(null);
    }

    @Override
    public GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                          long cpuLimitNs, long memoryLimitBytes) {
        return GoJudgeCommand.builder()
                .args("/usr/bin/python3", "main.py")
                .env(DEFAULT_ENV)
                .stdin(inputText)
                .cpuLimitNs(cpuLimitNs)
                .memoryLimitBytes(memoryLimitBytes)
                .procLimit(50)
                .copyInContent("main.py", code)
                .copyOut("stdout", "stderr")
                .stdoutMax(RUN_STDOUT_MAX)
                .stderrMax(RUN_STDERR_MAX)
                .build();
    }
}
