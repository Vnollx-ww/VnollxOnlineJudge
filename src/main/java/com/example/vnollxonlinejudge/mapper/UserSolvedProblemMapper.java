package com.example.vnollxonlinejudge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;
import com.example.vnollxonlinejudge.model.vo.statistics.ProblemSolvedCountVo;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

@Mapper
public interface UserSolvedProblemMapper extends BaseMapper<UserSolvedProblem> {

    /** 批量查询多道题目的通过人数（去重用户数）。 */
    @Select("<script>SELECT problem_id AS problemId, COUNT(DISTINCT user_id) AS solvedCount " +
            "FROM user_solved_problem WHERE competition_id = 0 AND problem_id IN " +
            "<foreach collection='problemIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY problem_id</script>")
    List<ProblemSolvedCountVo> countDistinctUsersByProblemIds(@Param("problemIds") Collection<Long> problemIds);

    /**
     * 原子地写入首次通过记录：已存在时影响行数为 0。
     * 并发评测同一用户同一题目时，只有一条 INSERT 能成功，用于可靠判定“首次 AC”。
     */
    @Insert("INSERT IGNORE INTO user_solved_problem (user_id, problem_id, competition_id, problem_name) " +
            "VALUES (#{userId}, #{problemId}, #{competitionId}, #{problemName})")
    int insertIgnore(@Param("userId") Long userId,
                     @Param("problemId") Long problemId,
                     @Param("competitionId") Long competitionId,
                     @Param("problemName") String problemName);
}
