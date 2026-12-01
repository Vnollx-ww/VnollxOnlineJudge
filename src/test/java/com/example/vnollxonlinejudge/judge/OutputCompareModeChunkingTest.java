package com.example.vnollxonlinejudge.judge;

import com.example.vnollxonlinejudge.judge.languages.LanguageRunner;
import com.example.vnollxonlinejudge.judge.modes.JudgeContext;
import com.example.vnollxonlinejudge.judge.modes.StandardMode;
import com.example.vnollxonlinejudge.model.result.RunResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutputCompareModeChunkingTest {

    @Mock private LanguageRunner runner;
    @TempDir Path tempDir;

    private final List<Integer> chunkSizes = new ArrayList<>();

    @Test
    void stopsAtFirstChunkWhenEarlyCaseFails() throws Exception {
        stubRunner(Set.of(0));

        RunResult result = new StandardMode().evaluate(context(createCases(12)), JudgeSupport.emptyResult());

        assertThat(result.getStatus()).isEqualTo(JudgeStatuses.WRONG_ANSWER);
        assertThat(result.getPassCount()).isZero();
        assertThat(chunkSizes).containsExactly(5);
    }

    @Test
    void continuesToNextChunkWhenFirstChunkPasses() throws Exception {
        stubRunner(Set.of(5));

        RunResult result = new StandardMode().evaluate(context(createCases(12)), JudgeSupport.emptyResult());

        assertThat(result.getStatus()).isEqualTo(JudgeStatuses.WRONG_ANSWER);
        assertThat(result.getPassCount()).isEqualTo(5);
        assertThat(chunkSizes).containsExactly(5, 7);
    }

    @Test
    void allPassReturnsAcceptedWithFullPassCount() throws Exception {
        stubRunner(Set.of());

        RunResult result = new StandardMode().evaluate(context(createCases(12)), JudgeSupport.emptyResult());

        assertThat(result.getStatus()).isEqualTo(JudgeStatuses.ACCEPTED);
        assertThat(result.getPassCount()).isEqualTo(12);
        assertThat(chunkSizes).containsExactly(5, 7);
    }

    @Test
    void processFailureStopsExecutionAndKeepsPassCount() throws Exception {
        when(runner.runBatch(any(), anyString(), anyString(), anyList(), anyLong(), anyLong()))
                .thenAnswer(invocation -> {
                    List<String> inputs = invocation.getArgument(3);
                    chunkSizes.add(inputs.size());
                    List<GoJudgeResult> results = new ArrayList<>(inputs.size());
                    for (String input : inputs) {
                        int index = Integer.parseInt(input.substring("input-".length()));
                        GoJudgeResult result = new GoJudgeResult();
                        result.setTime(1_000_000L);
                        result.setMemory(1024L);
                        if (index == 2) {
                            result.setStatus("Time Limit Exceeded");
                        } else {
                            result.setStatus("Accepted");
                            result.setFiles(Map.of("stdout", "answer-" + index));
                        }
                        results.add(result);
                    }
                    return results;
                });

        RunResult result = new StandardMode().evaluate(context(createCases(12)), JudgeSupport.emptyResult());

        assertThat(result.getStatus()).isEqualTo(JudgeStatuses.TIME_LIMIT);
        assertThat(result.getPassCount()).isEqualTo(2);
        assertThat(chunkSizes).containsExactly(5);
    }

    private void stubRunner(Set<Integer> wrongCases) {
        when(runner.runBatch(any(), anyString(), anyString(), anyList(), anyLong(), anyLong()))
                .thenAnswer(invocation -> {
                    List<String> inputs = invocation.getArgument(3);
                    chunkSizes.add(inputs.size());
                    List<GoJudgeResult> results = new ArrayList<>(inputs.size());
                    for (String input : inputs) {
                        int index = Integer.parseInt(input.substring("input-".length()));
                        String stdout = wrongCases.contains(index) ? "wrong-" + index : "answer-" + index;
                        GoJudgeResult result = new GoJudgeResult();
                        result.setStatus("Accepted");
                        result.setTime(1_000_000L);
                        result.setMemory(1024L);
                        result.setFiles(Map.of("stdout", stdout));
                        results.add(result);
                    }
                    return results;
                });
    }

    private List<TestCase> createCases(int count) throws Exception {
        List<TestCase> cases = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Path input = tempDir.resolve("in-" + i + ".txt");
            Path output = tempDir.resolve("out-" + i + ".txt");
            Files.writeString(input, "input-" + i);
            Files.writeString(output, "answer-" + i);
            cases.add(new TestCase(input, output));
        }
        return cases;
    }

    private JudgeContext context(List<TestCase> cases) {
        return new JudgeContext(
                null, runner, "code", "artifact", cases,
                1_000_000_000L, 256L * 1024 * 1024, 1000L, 1e-4, null, null);
    }
}
