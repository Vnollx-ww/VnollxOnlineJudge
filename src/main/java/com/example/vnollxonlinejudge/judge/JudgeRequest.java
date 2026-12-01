package com.example.vnollxonlinejudge.judge;

import lombok.Data;

/** 正式提交评测所需的元数据（原 judge-agent /judge/submit 请求体）。 */
@Data
public class JudgeRequest {
    private Long submissionId;
    private Long problemId;
    private String dataVersion;
    private String language;
    private String code;
    private Long timeLimit;
    private Long memoryLimit;
    private String judgeMode = "standard";
    private Double floatTolerance;
    private String checkerFile;
    /** true 表示按测试点累计得分（OI 赛后结算）：跑完全部测试点，统计所有通过的点。 */
    private boolean countAllTests;
}
