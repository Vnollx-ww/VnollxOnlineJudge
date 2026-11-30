package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionProblemMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.entity.CompetitionProblem;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.service.*;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CompetitionProblemServiceImpl  extends ServiceImpl<CompetitionProblemMapper,CompetitionProblem>  implements CompetitionProblemService {
    private final ProblemService problemService;
    private final CompetitionAccessService competitionAccessService;

    @Autowired
    public CompetitionProblemServiceImpl(ProblemService problemService,
                                         CompetitionAccessService competitionAccessService) {
        this.problemService=problemService;
        this.competitionAccessService=competitionAccessService;
    }

    @Override
    public void assertProblemVisible(Long problemId, Long userId) {
        if (problemId == null) {
            return;
        }
        List<Competition> competitions = this.baseMapper.selectCompetitionsByProblemId(problemId);
        if (competitions == null || competitions.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(DateTimeUtils.BEIJING_ZONE);
        for (Competition competition : competitions) {
            LocalDateTime begin = DateTimeUtils.parseOrNull(competition.getBeginTime());
            LocalDateTime end = DateTimeUtils.parseOrNull(competition.getEndTime());
            if (begin == null || end == null || now.isAfter(end)) {
                continue;
            }
            if (now.isBefore(begin)) {
                throw new BusinessException("题目尚未开放");
            }
            if (!competitionAccessService.hasAccess(competition, userId)) {
                throw new BusinessException("题目尚未开放");
            }
        }
    }
    @Override
    public List<CompetitionProblem> getProblemList(Long competitionId) {
        return lambdaQuery()
                .eq(CompetitionProblem::getCompetitionId, competitionId)
                .orderByAsc(CompetitionProblem::getProblemOrder)
                .orderByAsc(CompetitionProblem::getId)
                .list();
    }

    @Override
    public boolean exists(Long competitionId, Long problemId) {
        if (competitionId == null || problemId == null) {
            return false;
        }
        return lambdaQuery()
                .eq(CompetitionProblem::getCompetitionId, competitionId)
                .eq(CompetitionProblem::getProblemId, problemId)
                .exists();
    }

    @Override
    public void batchUpdateCounts(Long competitionId, List<CompetitionProblemStatVo> stats) {
        if (competitionId == null || stats == null || stats.isEmpty()) {
            return;
        }
        this.baseMapper.batchUpdateCounts(competitionId, stats);
    }

    @Override
    public void deleteCompetition(Long id) {
        QueryWrapper<CompetitionProblem> wrapper=new QueryWrapper<>();
        wrapper.eq("competition_id",id);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public void addRecord(Long problemId, Long competitionId) {
        if (problemService.getProblemTitleRow(problemId) == null) {
            throw new BusinessException("题目不存在");
        }
        QueryWrapper<CompetitionProblem>wrapper=new QueryWrapper<>();
        wrapper.eq("problem_id",problemId);
        wrapper.eq("competition_id",competitionId);
        if (this.count(wrapper)!=0){
            throw new BusinessException("题目已存在于比赛中");
        }
        CompetitionProblem competitionProblem=new CompetitionProblem();
        competitionProblem.setCompetitionId(competitionId);
        competitionProblem.setProblemId(problemId);
        competitionProblem.setProblemOrder(getProblemCount(competitionId) + 1);
        this.save(competitionProblem);
    }

    @Override
    public void addRecords(Long competitionId, List<Long> problemIds) {
        if (competitionId == null || problemIds == null || problemIds.isEmpty()) {
            return;
        }
        Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(problemIds);
        for (Long problemId : problemIds) {
            if (!basicMap.containsKey(problemId)) {
                throw new BusinessException("题目不存在: " + problemId);
            }
        }
        Set<Long> existing = lambdaQuery()
                .eq(CompetitionProblem::getCompetitionId, competitionId)
                .in(CompetitionProblem::getProblemId, problemIds)
                .list()
                .stream()
                .map(CompetitionProblem::getProblemId)
                .collect(Collectors.toSet());
        int order = getProblemCount(competitionId);
        List<CompetitionProblem> toSave = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long problemId : problemIds) {
            if (existing.contains(problemId) || !seen.add(problemId)) {
                continue;
            }
            CompetitionProblem competitionProblem = new CompetitionProblem();
            competitionProblem.setCompetitionId(competitionId);
            competitionProblem.setProblemId(problemId);
            competitionProblem.setProblemOrder(++order);
            toSave.add(competitionProblem);
        }
        if (!toSave.isEmpty()) {
            this.saveBatch(toSave);
        }
    }

    @Override
    public void deleteProblemFromCompetition(Long problemId, Long competitionId) {
        QueryWrapper<CompetitionProblem> wrapper = new QueryWrapper<>();
        wrapper.eq("problem_id", problemId);
        wrapper.eq("competition_id", competitionId);
        
        if (this.count(wrapper) == 0) {
            throw new BusinessException("题目不在该比赛中");
        }

        this.baseMapper.delete(wrapper);
    }

    @Override
    public void reorderProblems(Long competitionId, List<Long> problemIds) {
        if (problemIds == null || problemIds.isEmpty()) {
            throw new BusinessException("题目顺序不能为空");
        }
        List<CompetitionProblem> records = getProblemList(competitionId);
        if (records.size() != problemIds.size()) {
            throw new BusinessException("题目列表不完整，请刷新后重试");
        }
        for (Long problemId : problemIds) {
            boolean exists = records.stream().anyMatch(item -> item.getProblemId().equals(problemId));
            if (!exists) {
                throw new BusinessException("题目不在该比赛中");
            }
        }
        for (int i = 0; i < problemIds.size(); i++) {
            update(new LambdaUpdateWrapper<CompetitionProblem>()
                    .set(CompetitionProblem::getProblemOrder, i + 1)
                    .eq(CompetitionProblem::getCompetitionId, competitionId)
                    .eq(CompetitionProblem::getProblemId, problemIds.get(i)));
        }
    }

    private Integer getProblemCount(Long competitionId) {
        QueryWrapper<CompetitionProblem> wrapper = new QueryWrapper<>();
        wrapper.eq("competition_id", competitionId);
        return Math.toIntExact(this.count(wrapper));
    }
}
