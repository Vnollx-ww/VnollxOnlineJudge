package com.example.vnollxonlinejudge.model.vo.submission;

import com.example.vnollxonlinejudge.model.entity.Submission;
import lombok.Data;

@Data
public class SubmissionVo {
    private Long id;
    private Long competitionId;
    private String userName;
    private String problemName;
    private String status;
    private String code;
    private String createTime;
    private String language;
    private Long time;
    private Long memory;
    private Long userId;
    private Long problemId;
    private String errorInfo;
    private Integer passCount;
    private Integer testCount;
    /**
     * 仅当 status="等待评测" 时由列表查询懒填充：
     * 当前提交在评测队列中前方还有多少条同样处于"等待评测"的提交。
     * 其他状态保持 null。
     */
    private Integer queueAhead;
    public SubmissionVo(){
    }
    public SubmissionVo(Submission submission){
        this(submission, false);
    }

    /**
     * @param keepJudgeDetail IOI 等实时按测试点计分的比赛需要保留 passCount/testCount 供展示；
     *                        ACM/OI 仍按原逻辑隐藏判题细节。
     */
    public SubmissionVo(Submission submission, boolean keepJudgeDetail){
        this.id=submission.getId();
        this.competitionId=submission.getCompetitionId();
        this.userName=submission.getUserName();
        this.problemName=submission.getProblemName();
        this.status=submission.getStatus();
        this.code=submission.getCode();
        this.createTime=submission.getCreateTime();
        this.language=submission.getLanguage();
        this.time=submission.getTime();
        this.memory=submission.getMemory();
        this.userId=submission.getUserId();
        this.problemId=submission.getProblemId();
        this.errorInfo=submission.getErrorInfo();
        this.passCount=submission.getPassCount();
        this.testCount=submission.getTestCount();
        this.queueAhead=submission.getQueueAhead();
        if (submission.getCompetitionId() != null && submission.getCompetitionId() != 0) {
            this.errorInfo = null;
            if (!keepJudgeDetail) {
                this.passCount = null;
                this.testCount = null;
            }
        }
    }
}
