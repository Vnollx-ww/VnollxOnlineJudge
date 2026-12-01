package com.example.vnollxonlinejudge.service;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionRanklistVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemBriefVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;

import java.util.List;

public interface CompetitionService {
    CompetitionVo getCompetitionById(Long id);

    CompetitionVo createCompetition(String title,String description,String beginTime,String endTime,String password,Boolean needPassword,String participantType,String rule);
    CompetitionVo updateCompetition(Long id,String title,String description,String beginTime,String endTime,String password,Boolean needPassword,String participantType,String rule);
    List<CompetitionVo> getCompetitionList(int pageNum, int pageSize, String keyword);
    Long getCount(String keyword);
    void checkParticipation(Long competitionId, Long userId);

    List<CompetitionProblemBriefVo> getProblemList(Long competitionId, Long userId);
    List<UserVo> getUserList(Long competitionId);
    CompetitionRanklistVo getRanklist(Long competitionId);
    List<CompetitionRanklistVo.SubmissionRankVo> getRanklistSubmissions(Long competitionId, Long userId);
    void judgeIsOpenById(String now, Long id);
    void judgeIsEndById(String now,Long id);
    void deleteCompetition(Long id);
    void addNumber(Long id);
    void addNumber(Long id, int delta);
    Long getCompetitionCount();

    /** 以 submission 表为准重算比赛统计并覆盖落库（幂等，供结算定时任务调用）。 */
    void settleStats(Long competitionId);

    /**
     * OI 保存代码落库后调用：若比赛已被标记“已结算”，翻回“未结算”，
     * 保证这条“已保存”记录会被下一轮结算扫描到（防止保存晚于结算收尾检查而漏评）。
     */
    void reopenSettlement(Long competitionId);
}
