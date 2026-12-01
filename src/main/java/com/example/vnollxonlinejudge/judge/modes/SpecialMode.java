package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.GoJudgeClient;
import com.example.vnollxonlinejudge.judge.GoJudgeCommand;
import com.example.vnollxonlinejudge.judge.GoJudgeResult;
import com.example.vnollxonlinejudge.judge.JudgeStatuses;
import com.example.vnollxonlinejudge.judge.JudgeSupport;
import com.example.vnollxonlinejudge.judge.TestCase;
import com.example.vnollxonlinejudge.model.result.RunResult;
import org.springframework.stereotype.Component;

/**
 * 构造题判题模式（Special Judge）：编译管理员提供的 C++ Checker，
 * 每个测试点把输入与选手输出交给 Checker 判定。
 */
@Component
public class SpecialMode implements JudgeMode {

    private static final String CHECKER_WA_MESSAGE = "输出的答案未通过检验。";
    private static final long CHECKER_CPU_LIMIT_NS = 10_000_000_000L;
    private static final long CHECKER_MEMORY_BYTES = 512L * 1024 * 1024;
    private static final long CHECKER_FILE_MAX = 1024L * 1024;

    @Override
    public String name() {
        return "special";
    }

    @Override
    public boolean requireOutput() {
        return false;
    }

    @Override
    public RunResult evaluate(JudgeContext context, RunResult result) {
        String checkerSource = context.dataService().loadCheckerSource(context.checkerFile());
        CheckerCompile compile = compileChecker(context.session(), checkerSource);
        if (!compile.ok()) {
            result.setStatus(JudgeStatuses.COMPILE_ERROR);
            result.getFiles().setStderr(compile.stderr());
            return result;
        }

        String checkerId = compile.artifactId();
        try {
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
                    result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                    return result;
                }

                String participantOutput = run.stdout();
                GoJudgeResult checkerResult = runChecker(
                        context.session(), checkerId, inputText, participantOutput);
                int exitStatus = checkerResult.getExitStatus() == null ? 0 : checkerResult.getExitStatus();
                if (!"Accepted".equals(checkerResult.getStatus()) || exitStatus != 0) {
                    result.setStatus(JudgeStatuses.WRONG_ANSWER);
                    RunResult.Files files = new RunResult.Files();
                    files.setStdout(participantOutput);
                    files.setStderr(CHECKER_WA_MESSAGE);
                    result.setFiles(files);
                    result.setCaseInput(JudgeSupport.truncate(inputText, JudgeSupport.CASE_DETAIL_MAX_CHARS));
                    return result;
                }

                result.setPassCount(index);
                index++;
            }
            // 所有测试点通过：显式标记 AC，避免 status 为 null 被前端显示为“未知状态”
            result.setStatus(JudgeStatuses.ACCEPTED);
            return result;
        } finally {
            context.session().deleteFile(checkerId);
        }
    }

    private CheckerCompile compileChecker(GoJudgeClient.Session session, String code) {
        GoJudgeCommand command = GoJudgeCommand.builder()
                .args("/usr/bin/g++", "-std=gnu++23", "-O0", "-pipe", "checker.cc", "-o", "a")
                .env("PATH=/usr/bin:/bin")
                .stdin("")
                .cpuLimitNs(CHECKER_CPU_LIMIT_NS)
                .memoryLimitBytes(CHECKER_MEMORY_BYTES)
                .procLimit(50)
                .copyInContent("checker.cc", code)
                .copyOut("stdout", "stderr")
                .copyOutCached("a")
                .build();
        GoJudgeResult result = session.runOne(command.toMap());
        if ("Accepted".equals(result.getStatus())) {
            String checkerId = result.fileId("a");
            if (checkerId != null) {
                return new CheckerCompile(true, checkerId, null);
            }
        }
        String stderr = result.stderr();
        return new CheckerCompile(false, null,
                stderr == null ? "Checker 编译错误" : stderr);
    }

    private GoJudgeResult runChecker(GoJudgeClient.Session session, String checkerId,
                                     String inputText, String participantOutput) {
        GoJudgeCommand command = GoJudgeCommand.builder()
                .args("a", "input.txt", "answer.txt", "output.txt")
                .env("PATH=/usr/bin:/bin")
                .stdin("")
                .cpuLimitNs(CHECKER_CPU_LIMIT_NS)
                .memoryLimitBytes(CHECKER_MEMORY_BYTES)
                .procLimit(50)
                .copyInFileId("a", checkerId)
                .copyInContent("input.txt", inputText)
                .copyInContent("answer.txt", "")
                .copyInContent("output.txt", participantOutput)
                .copyOut("stdout", "stderr")
                .stdoutMax(CHECKER_FILE_MAX)
                .stderrMax(CHECKER_FILE_MAX)
                .build();
        return session.runOne(command.toMap());
    }

    private record CheckerCompile(boolean ok, String artifactId, String stderr) {
    }
}
