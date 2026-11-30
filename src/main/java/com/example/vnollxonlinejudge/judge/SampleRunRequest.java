package com.example.vnollxonlinejudge.judge;

import lombok.Data;

/** 样例运行 / 自定义输入运行请求（原 judge-agent /judge/run-sample 请求体）。 */
@Data
public class SampleRunRequest {
    private String language;
    private String code;
    private String inputExample = "";
    private String outputExample;
    private Long timeLimit;
    private Long memoryLimit;
    private String judgeMode = "standard";
    private Double floatTolerance;
}
