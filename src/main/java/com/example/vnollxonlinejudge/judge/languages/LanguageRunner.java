package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import com.example.vnollxonlinejudge.judge.GoJudgeResult;

import java.util.List;

/**
 * 每种语言一个 LanguageRunner，封装编译命令与单测试点运行命令。
 * 新增语言只加一个实现类并注册为 Spring Bean，不需要改 engine。
 */
public interface LanguageRunner {

    String name();

    default List<String> aliases() {
        return List.of();
    }

    CompileResult compile(GoJudgeClient.Session session, String code);

    GoJudgeCommand buildRunCommand(String code, String artifactId, String inputText,
                                   long cpuLimitNs, long memoryLimitBytes);

    default GoJudgeResult run(GoJudgeClient.Session session, String code, String artifactId,
                              String inputText, long cpuLimitNs, long memoryLimitBytes) {
        GoJudgeCommand command = buildRunCommand(code, artifactId, inputText, cpuLimitNs, memoryLimitBytes);
        return session.runOne(command.toMap());
    }
}
