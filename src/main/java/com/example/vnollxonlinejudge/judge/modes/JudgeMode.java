package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.model.result.RunResult;

/**
 * 每种判题模式（standard / float / special）对应一个 JudgeMode。
 * 新增模式只加一个 Spring Bean，不需要改 engine。
 */
public interface JudgeMode {

    String name();

    /** 是否要求每个测试点必须有 .out（special 模式下不要求）。 */
    default boolean requireOutput() {
        return true;
    }

    /** 逐测试点评测，把结果写入 result 并返回。 */
    RunResult evaluate(JudgeContext context, RunResult result);
}
