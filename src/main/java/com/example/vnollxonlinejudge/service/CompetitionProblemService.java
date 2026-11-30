package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.CompetitionProblem;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;

import java.util.List;

public interface CompetitionProblemService {
    List<CompetitionProblem> getProblemList(Long competitionId);
    /** (competitionId, problemId) 是否已绑定。 */
    boolean exists(Long competitionId, Long problemId);

    /** 全局题目详情访问控制：比赛未开始或密码未验证时拒绝。 */
    void assertProblemVisible(Long problemId, Long userId);
    /** 批量覆盖比赛题目的通过数/提交数（结算任务使用，幂等）。 */
    void batchUpdateCounts(Long competitionId, List<CompetitionProblemStatVo> stats);
    void deleteCompetition(Long id);
    void addRecord(Long problemId,Long competitionId);
    void addRecords(Long competitionId, List<Long> problemIds);
    void deleteProblemFromCompetition(Long problemId, Long competitionId);
    void reorderProblems(Long competitionId, List<Long> problemIds);
}
