package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.model.entity.CompetitionUser;
import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;
import com.example.vnollxonlinejudge.mapper.UserSolvedProblemMapper;
import com.example.vnollxonlinejudge.service.UserSolvedProblemService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
@Service
public class UserSolvedProblemServiceImpl extends ServiceImpl<UserSolvedProblemMapper, UserSolvedProblem> implements UserSolvedProblemService {
    @Override
    public void createUserSolveProblem(Long userId, Long problemId, Long competitionId,String problemName) {
        LambdaQueryWrapper<UserSolvedProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserSolvedProblem::getUserId, userId)
                .eq(UserSolvedProblem::getProblemId, problemId)
                .eq(UserSolvedProblem::getCompetitionId, competitionId);

        // 先检查是否已存在记录
        if (this.baseMapper.selectCount(wrapper) == 0) {
            UserSolvedProblem record = new UserSolvedProblem();
            record.setUserId(userId);
            record.setProblemId(problemId);
            record.setCompetitionId(competitionId);
            record.setProblemName(problemName);
            this.save(record);
        }
    }

    @Override
    public boolean insertSolveRecordIfAbsent(Long userId, Long problemId, Long competitionId, String problemName) {
        if (userId == null || problemId == null || competitionId == null) {
            return false;
        }
        String name = problemName;
        if (name != null && name.length() > 100) {
            name = name.substring(0, 100);
        }
        return this.baseMapper.insertIgnore(userId, problemId, competitionId, name) == 1;
    }

    @Override
    public List<UserSolvedProblem> getSolveProblem(Long userId) {
        LambdaQueryWrapper<UserSolvedProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserSolvedProblem::getUserId, userId)
                .eq(UserSolvedProblem::getCompetitionId, 0);
        return this.list(wrapper);
    }

    @Override
    public UserSolvedProblem judgeUserIsPass(Long problemId, Long userId, Long competitionId) {
        LambdaQueryWrapper<UserSolvedProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserSolvedProblem::getUserId, userId)
                .eq(UserSolvedProblem::getProblemId, problemId)
                .eq(UserSolvedProblem::getCompetitionId, competitionId);
        return this.getOne(wrapper);
    }

    @Override
    public Set<Long> getSolvedProblemIdsInCompetition(Long userId, Long competitionId) {
        if (userId == null) {
            return new HashSet<>();
        }
        LambdaQueryWrapper<UserSolvedProblem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserSolvedProblem::getUserId, userId)
                .eq(UserSolvedProblem::getCompetitionId, competitionId);
        return this.list(wrapper).stream()
                .map(UserSolvedProblem::getProblemId)
                .collect(Collectors.toSet());
    }

    @Override
    public void deleteCompetition(Long competitionId) {
        QueryWrapper<UserSolvedProblem> wrapper=new QueryWrapper<>();
        wrapper.eq("competition_id",competitionId);
        this.remove(wrapper);
    }
}
