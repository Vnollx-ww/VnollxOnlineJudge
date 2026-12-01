package com.example.vnollxonlinejudge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import com.example.vnollxonlinejudge.model.vo.statistics.DailySubmissionVO;
import com.example.vnollxonlinejudge.model.vo.statistics.ErrorPatternStatVO;
import com.example.vnollxonlinejudge.model.vo.statistics.LanguageStatVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SubmissionMapper extends BaseMapper<Submission> {

    /**
     * 个人赛每题提交数 / 通过用户数（已保存、等待评测、评测中、判题错误不计入）。
     * 已保存仅出现在 OI 赛制，比赛进行中不能算提交；赛后结算判完一条计入一条，
     * 与排行榜表头口径保持一致。
     */
    @Select("SELECT problem_id AS problemId, COUNT(*) AS submitCount, " +
            "COUNT(DISTINCT CASE WHEN status = '答案正确' THEN user_id END) AS passCount " +
            "FROM submission WHERE competition_id = #{competitionId} " +
            "AND status NOT IN ('已保存','等待评测','评测中','判题错误') GROUP BY problem_id")
    List<CompetitionProblemStatVo> countProblemStatsByUser(@Param("competitionId") Long competitionId);

    /** 团队赛每题提交数 / 通过队伍数（管理员无队伍的测试提交不计入；统计口径同个人赛） */
    @Select("SELECT problem_id AS problemId, COUNT(*) AS submitCount, " +
            "COUNT(DISTINCT CASE WHEN status = '答案正确' THEN team_id END) AS passCount " +
            "FROM submission WHERE competition_id = #{competitionId} AND team_id IS NOT NULL " +
            "AND status NOT IN ('已保存','等待评测','评测中','判题错误') GROUP BY problem_id")
    List<CompetitionProblemStatVo> countProblemStatsByTeam(@Param("competitionId") Long competitionId);

    /** 按状态统计提交数（常见错误模式） */
    @Select("SELECT status AS status, COUNT(*) AS count FROM submission WHERE status IS NOT NULL AND status != '' GROUP BY status ORDER BY count DESC")
    List<ErrorPatternStatVO> countByStatus();

    /** 按语言统计提交数 */
    @Select("SELECT language AS language, COUNT(*) AS count FROM submission WHERE language IS NOT NULL AND language != '' GROUP BY language ORDER BY count DESC")
    List<LanguageStatVO> countByLanguage();

    /** 按日期统计提交数（近 N 天，create_time 格式 yyyy-MM-dd HH:mm:ss） */
    @Select("SELECT LEFT(create_time, 10) AS date, COUNT(*) AS count FROM submission WHERE create_time >= #{startDate} GROUP BY LEFT(create_time, 10) ORDER BY date ASC")
    List<DailySubmissionVO> countByDate(@Param("startDate") String startDate);

    /** 按用户+日期统计提交数（学习分析：某用户近 N 天每日提交量） */
    @Select("SELECT LEFT(create_time, 10) AS date, COUNT(*) AS count FROM submission WHERE create_time >= #{startDate} AND user_id = #{userId} GROUP BY LEFT(create_time, 10) ORDER BY date ASC")
    List<DailySubmissionVO> countByDateAndUser(@Param("startDate") String startDate, @Param("userId") Long userId);
}

