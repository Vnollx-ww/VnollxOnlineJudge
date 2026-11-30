package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.model.entity.CompetitionUser;

import java.util.List;

public interface CompetitionUserService {
    List<CompetitionUser> getUserList(Long competitionId);
    void createRecord(Long competitionId,Long userId,String name);
    void finishCompetition(Long competitionId, Long userId);
    boolean hasFinishedCompetition(Long competitionId, Long userId);
    void deleteCompetition(Long id);
    /** 批量覆盖个人赛用户的通过数/罚时（结算任务使用，幂等）。 */
    void batchUpsertUserStats(List<CompetitionUser> users);
}
