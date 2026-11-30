package com.example.vnollxonlinejudge.judge.languages;

import com.example.vnollxonlinejudge.judge.CompileResult;
import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import com.example.vnollxonlinejudge.judge.GoJudgeResult;
import com.example.vnollxonlinejudge.judge.JudgeStatuses;

/** 需要编译的语言共用的编译流程：编译、取缓存产物、失败状态翻译。 */
public abstract class AbstractLanguageRunner implements LanguageRunner {

    protected static final long MB = 1024L * 1024L;
    protected static final long COMPILE_MEMORY_BYTES = 512L * MB;
    protected static final long COMPILE_FILE_MAX = 10L * MB;
    protected static final long RUN_STDOUT_MAX = 64L * MB;
    protected static final long RUN_STDERR_MAX = 1L * MB;
    protected static final String[] DEFAULT_ENV = {"PATH=/usr/bin:/bin"};

    protected CompileResult compileWithArtifact(GoJudgeClient.Session session,
                                                String[] args,
                                                String[] env,
                                                String sourceName,
                                                String code,
                                                String artifactName,
                                                long cpuLimitNs,
                                                int procLimit) {
        GoJudgeCommand command = GoJudgeCommand.builder()
                .args(args)
                .env(env)
                .stdin("")
                .cpuLimitNs(cpuLimitNs)
                .memoryLimitBytes(COMPILE_MEMORY_BYTES)
                .procLimit(procLimit)
                .copyInContent(sourceName, code)
                .copyOut("stdout", "stderr")
                .copyOutCached(artifactName)
                .stdoutMax(COMPILE_FILE_MAX)
                .stderrMax(COMPILE_FILE_MAX)
                .build();
        GoJudgeResult result = session.runOne(command.toMap());
        if ("Accepted".equals(result.getStatus())) {
            String artifactId = result.fileId(artifactName);
            if (artifactId != null) {
                return CompileResult.success(artifactId);
            }
        }
        String status = "Memory Limit Exceeded".equals(result.getStatus())
                ? JudgeStatuses.MEMORY_LIMIT
                : JudgeStatuses.COMPILE_ERROR;
        String stderr = result.stderr();
        return CompileResult.failure(status, stderr == null ? JudgeStatuses.COMPILE_ERROR : stderr);
    }

    protected GoJudgeCommand.Builder runCommandBuilder(String[] args, String[] env,
                                                       String artifactName, String artifactId,
                                                       String inputText,
                                                       long cpuLimitNs, long memoryLimitBytes,
                                                       int procLimit) {
        return GoJudgeCommand.builder()
                .args(args)
                .env(env)
                .stdin(inputText)
                .cpuLimitNs(cpuLimitNs)
                .memoryLimitBytes(memoryLimitBytes)
                .procLimit(procLimit)
                .copyInFileId(artifactName, artifactId)
                .copyOut("stdout", "stderr")
                .stdoutMax(RUN_STDOUT_MAX)
                .stderrMax(RUN_STDERR_MAX);
    }
}
