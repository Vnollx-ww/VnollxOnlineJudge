package com.example.vnollxonlinejudge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.entity.CompetitionProblem;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CompetitionProblemMapper extends BaseMapper<CompetitionProblem> {

    /** 查询引用了某题目的比赛，用于全局题目详情的访问控制。 */
    @Select("SELECT c.id, c.need_password, c.password, c.begin_time, c.end_time " +
            "FROM competition_problem cp JOIN competition c ON c.id = cp.competition_id " +
            "WHERE cp.problem_id = #{problemId}")
    List<Competition> selectCompetitionsByProblemId(@Param("problemId") Long problemId);

    /**
     * 批量覆盖比赛题目的通过数/提交数（单条 CASE WHEN 语句，避免逐题 SQL）。
     */
    @Update({
            "<script>",
            "UPDATE competition_problem SET",
            "pass_count = CASE problem_id",
            "<foreach collection='list' item='s' separator=' '>WHEN #{s.problemId} THEN #{s.passCount}</foreach>",
            "END,",
            "submit_count = CASE problem_id",
            "<foreach collection='list' item='s' separator=' '>WHEN #{s.problemId} THEN #{s.submitCount}</foreach>",
            "END",
            "WHERE competition_id = #{competitionId} AND problem_id IN",
            "<foreach collection='list' item='s' open='(' separator=',' close=')'>#{s.problemId}</foreach>",
            "</script>"
    })
    int batchUpdateCounts(@Param("competitionId") Long competitionId, @Param("list") List<CompetitionProblemStatVo> list);
}
