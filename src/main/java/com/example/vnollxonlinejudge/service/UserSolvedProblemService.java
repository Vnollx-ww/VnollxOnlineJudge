package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;

import java.util.List;
import java.util.Set;

public interface UserSolvedProblemService {
    void createUserSolveProblem(Long userId,Long problemId,Long competitionId,String problemName);

    /**
     * 原子写入首次通过记录。
     * @return true 表示本次插入了新记录（即该用户在该比赛中首次 AC 此题）
     */
    boolean insertSolveRecordIfAbsent(Long userId, Long problemId, Long competitionId, String problemName);
    List<UserSolvedProblem> getSolveProblem(Long userId);
    UserSolvedProblem judgeUserIsPass(Long problemId, Long userId, Long competitionId);

    /** 用户在某场比赛中已通过的题目 id */
    Set<Long> getSolvedProblemIdsInCompetition(Long userId, Long competitionId);

    void deleteCompetition(Long competitionId);
}
