package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.entity.CompetitionUser;
import com.example.vnollxonlinejudge.mapper.CompetitionUserMapper;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.service.CompetitionUserService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.List;
@Service
public class CompetitionUserServiceImpl extends ServiceImpl<CompetitionUserMapper, CompetitionUser> implements CompetitionUserService {
    private final CompetitionService competitionService;

    @Autowired
    public CompetitionUserServiceImpl(@Lazy CompetitionService competitionService) {
        this.competitionService=competitionService;
    }
    @Override
    public List<CompetitionUser> getUserList(Long competitionId) {
        return lambdaQuery()
                .eq(CompetitionUser::getCompetitionId, competitionId)
                .list();
    }
    @Override
    public void createRecord(Long competitionId, Long userId, String name) {
        if (competitionId == null || userId == null) {
            return;
        }
        // INSERT IGNORE：记录已存在时影响行数为 0，幂等且不再依赖唯一键异常控制流程。
        String safeName = name == null ? "" : name;
        if (safeName.length() > 50) {
            safeName = safeName.substring(0, 50);
        }
        int inserted = this.baseMapper.insertIgnoreRecord(competitionId, userId, safeName);
        if (inserted == 1) {
            // 仅个人赛通过 createRecord 累加 number；团队赛在团队注册时已经计入，避免重复累加导致计数膨胀。
            if (!"TEAM".equalsIgnoreCase(competitionService.getCompetitionById(competitionId).getParticipantType())) {
                competitionService.addNumber(competitionId);
            }
        }
    }

    @Override
    public void finishCompetition(Long competitionId, Long userId) {
        CompetitionUser record = lambdaQuery()
                .eq(CompetitionUser::getCompetitionId, competitionId)
                .eq(CompetitionUser::getUserId, userId)
                .one();
        if (record == null) {
            throw new BusinessException("请先进入比赛后再结束比赛");
        }
        if (Boolean.TRUE.equals(record.getIsEnded())) {
            return;
        }
        update(new LambdaUpdateWrapper<CompetitionUser>()
                .set(CompetitionUser::getIsEnded, true)
                .set(CompetitionUser::getEndedAt, DateTimeUtils.nowString())
                .eq(CompetitionUser::getCompetitionId, competitionId)
                .eq(CompetitionUser::getUserId, userId));
    }

    @Override
    public boolean hasFinishedCompetition(Long competitionId, Long userId) {
        if (competitionId == null || userId == null || competitionId <= 0) {
            return false;
        }
        CompetitionUser record = lambdaQuery()
                .select(CompetitionUser::getIsEnded)
                .eq(CompetitionUser::getCompetitionId, competitionId)
                .eq(CompetitionUser::getUserId, userId)
                .one();
        return record != null && Boolean.TRUE.equals(record.getIsEnded());
    }

    @Override
    public void deleteCompetition(Long id) {
        QueryWrapper<CompetitionUser> wrapper=new QueryWrapper<>();
        wrapper.eq("competition_id",id);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public void batchUpsertUserStats(List<CompetitionUser> users) {
        if (users == null || users.isEmpty()) {
            return;
        }
        this.baseMapper.batchUpsertUserStats(users);
    }
}
