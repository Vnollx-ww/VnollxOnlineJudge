package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import com.example.vnollxonlinejudge.model.vo.submission.SubmissionVo;
import com.example.vnollxonlinejudge.model.entity.Submission;

import java.util.List;
import java.util.Map;

public interface SubmissionService {

    SubmissionVo getSubmissionById(Long id, Long requesterUserId);
    void addSubmission(Submission submission);
    void processSubmission(JudgeInfo judgeInfo,String result);
    /** 将前端语言值规范化为提交记录展示值。 */
    String normalizeLanguage(String option);
    /** OI：按比赛 + 题目 + 用户/队伍查唯一保存记录。 */
    Submission findOiSubmission(Long competitionId, Long problemId, Long userId, Long teamId);
    /** OI：覆盖保存同一用户/队伍同一题的代码。 */
    void saveOiSubmission(Submission submission);
    /** OI：查询当前用户（团队赛为所属队伍）已保存的代码。 */
    Submission getOiSubmissionForUser(Long competitionId, Long problemId, Long userId);
    /** OI 赛后评测结果：仅在满分通过时补 solve/tag，不做 ACM 实时统计。 */
    void processOiSubmission(JudgeInfo judgeInfo, String result);
    void deleteSubmissionsByProblemId(Long problemId);
    List<SubmissionVo> getSubmissionList(SubmissionQuery submissionQuery, Long requesterUserId);
    Long getCount(SubmissionQuery submissionQuery, Long requesterUserId);
    void deleteSubmissionsByCompetitionId(Long competitionId);

    /** 按 (competitionId, problemId) 统计比赛题目的提交数/通过数；team=true 时按队伍去重。 */
    Map<Long, CompetitionProblemStatVo> getProblemStats(Long competitionId, boolean team);

    /**
     * 覆盖提交的评测状态。仅写入非空字段（submission.memory 为 NOT NULL）。
     * @return true 表示确实更新到了记录
     */
    boolean updateSubmissionJudgeStatusBySnowflake(Long snowflakeId, String judgeStatus, Long time, Long memory, String errorInfo, Integer passCount, Integer testCount);

    /**
     * 将提交从等待/评测中原子地切换为“评测中”，防止重复投递导致重复评测。
     * @param allowJudgingStatus 消息被重新投递时允许从“评测中”重新开始（应用重启场景）
     */
    boolean tryMarkJudging(Long snowflakeId, boolean allowJudgingStatus);

    /** 评测失败时标记“判题错误”，但绝不覆盖已经产出的最终评测结果。 */
    boolean markJudgeErrorIfPending(Long snowflakeId, String errorInfo);
}
