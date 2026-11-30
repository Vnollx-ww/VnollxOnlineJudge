package com.example.vnollxonlinejudge.judge;

import com.example.vnollxonlinejudge.model.result.RunResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 与 judge-agent Python 实现对齐的核心行为测试。 */
class JudgeParityTest {

    @Test
    void ignoresWhitespaceAndLineEndings() {
        assertTrue(OutputComparator.equalsIgnoringWhitespace("1 2\r\n3\n", "1\t2  3"));
        assertTrue(OutputComparator.equalsIgnoringWhitespace("", " \n\t "));
        assertFalse(OutputComparator.equalsIgnoringWhitespace("1 2", "1 2 3"));
        assertFalse(OutputComparator.equalsIgnoringWhitespace("1 2", "1 3"));
    }

    @Test
    void floatToleranceUsesAbsoluteOrRelative() {
        assertTrue(OutputComparator.equalsWithFloatTolerance("1.0 2", "1.00001 2", 1e-4));
        assertTrue(OutputComparator.equalsWithFloatTolerance("1000000", "1000000.05", 1e-4));
        assertFalse(OutputComparator.equalsWithFloatTolerance("1.0", "1.01", 1e-4));
        assertFalse(OutputComparator.equalsWithFloatTolerance("abc", "1.0", 1e-4));
        assertFalse(OutputComparator.equalsWithFloatTolerance("1.0", "NaN", 1e-4));
        assertTrue(OutputComparator.equalsWithFloatTolerance("abc", "abc", 1e-4));
    }

    @Test
    void translatesGoJudgeStatuses() {
        assertEquals(JudgeStatuses.ACCEPTED, JudgeStatuses.translate("Accepted"));
        assertEquals(JudgeStatuses.TIME_LIMIT, JudgeStatuses.translate("Time Limit Exceeded"));
        assertEquals("运行时错误", JudgeStatuses.translate("Signalled"));
        assertEquals("非法系统调用", JudgeStatuses.translate("Dangerous Syscall"));
        assertEquals(JudgeStatuses.JUDGE_ERROR, JudgeStatuses.translate(null));
        assertEquals(JudgeStatuses.JUDGE_ERROR, JudgeStatuses.translate(""));
        assertEquals("Custom Status", JudgeStatuses.translate("Custom Status"));
    }

    @Test
    void alignsTleAndSignalledFields() {
        RunResult tle = JudgeSupport.emptyResult();
        tle.setTime(123L);
        tle.setRunTime(1L);
        JudgeStatuses.applyPostProcessing(tle, "Time Limit Exceeded", 1000, 256L * 1024 * 1024);
        assertEquals(JudgeStatuses.TIME_LIMIT, tle.getStatus());
        assertEquals(1_000_000_000L, tle.getTime());
        assertEquals(1000L, tle.getRunTime());

        RunResult re = JudgeSupport.emptyResult();
        JudgeStatuses.applyPostProcessing(re, "Signalled", 1000, 256L * 1024 * 1024);
        assertEquals("运行时错误", re.getStatus());
        assertEquals(256L, re.getMemory());
    }

    @Test
    void buildsGoJudgePayloadShape() {
        Map<String, Object> payload = GoJudgeCommand.builder()
                .args("a.cc", "-o", "a")
                .stdin("1 2")
                .cpuLimitNs(1_000_000_000L)
                .memoryLimitBytes(256L * 1024 * 1024)
                .procLimit(50)
                .copyInContent("a.cc", "int main(){}")
                .copyOut("stdout", "stderr")
                .copyOutCached("a")
                .build()
                .toMap();

        assertEquals(List.of("a.cc", "-o", "a"), payload.get("args"));
        assertEquals(1_000_000_000L, payload.get("cpuLimit"));
        assertEquals(256L * 1024 * 1024, payload.get("memoryLimit"));
        assertEquals(50, payload.get("procLimit"));
        assertEquals(Map.of("content", "1 2"), ((List<?>) payload.get("files")).get(0));
        assertEquals(Map.of("a.cc", Map.of("content", "int main(){}")), payload.get("copyIn"));
        assertEquals(List.of("a"), payload.get("copyOutCached"));
    }
}
