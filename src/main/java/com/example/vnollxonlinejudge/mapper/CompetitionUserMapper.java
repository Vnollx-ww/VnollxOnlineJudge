package com.example.vnollxonlinejudge.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.vnollxonlinejudge.model.entity.CompetitionUser;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CompetitionUserMapper extends BaseMapper<CompetitionUser> {

    /**
     * 幂等创建参赛记录：已存在时影响行数为 0，避免每次提交都触发唯一键异常。
     */
    @Insert("INSERT IGNORE INTO competition_user (competition_id, user_id, pass_count, penalty_time, name) " +
            "VALUES (#{competitionId}, #{userId}, 0, 0, #{name})")
    int insertIgnoreRecord(@Param("competitionId") Long competitionId, @Param("userId") Long userId, @Param("name") String name);

    /**
     * 批量覆盖个人赛用户的通过数/罚时；已存在的行只更新统计，不覆盖 name / is_ended。
     */
    @Insert({
            "<script>",
            "INSERT INTO competition_user (competition_id, user_id, pass_count, penalty_time, name) VALUES",
            "<foreach collection='list' item='u' separator=','>",
            "(#{u.competitionId}, #{u.userId}, #{u.passCount}, #{u.penaltyTime}, #{u.name})",
            "</foreach>",
            "ON DUPLICATE KEY UPDATE pass_count = VALUES(pass_count), penalty_time = VALUES(penalty_time)",
            "</script>"
    })
    int batchUpsertUserStats(@Param("list") List<CompetitionUser> list);
}
