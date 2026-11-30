package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.PracticeProblemMapper;
import com.example.vnollxonlinejudge.model.entity.PracticeProblem;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.service.PracticeProblemService;
import com.example.vnollxonlinejudge.service.ProblemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PracticeProblemServiceImpl extends ServiceImpl<PracticeProblemMapper, PracticeProblem> implements PracticeProblemService {
    
    private final ProblemService problemService;
    
    @Autowired
    public PracticeProblemServiceImpl(ProblemService problemService) {
        this.problemService = problemService;
    }
    
    @Override
    public List<PracticeProblem> getProblemList(Long practiceId) {
        return lambdaQuery()
                .eq(PracticeProblem::getPracticeId, practiceId)
                .orderByAsc(PracticeProblem::getProblemOrder)
                .list();
    }
    
    @Override
    public List<PracticeProblem> getProblemList(Long practiceId, Integer pageNum, Integer pageSize) {
        if (pageNum == null || pageSize == null || pageNum <= 0 || pageSize <= 0) {
            return getProblemList(practiceId);
        }

        Page<PracticeProblem> page = new Page<>(pageNum, pageSize);
        return lambdaQuery()
                .eq(PracticeProblem::getPracticeId, practiceId)
                .orderByAsc(PracticeProblem::getProblemOrder)
                .page(page)
                .getRecords();
    }
    
    @Override
    public List<PracticeProblem> getProblemListByPracticeIds(Collection<Long> practiceIds) {
        if (practiceIds == null || practiceIds.isEmpty()) {
            return List.of();
        }
        return lambdaQuery()
                .in(PracticeProblem::getPracticeId, practiceIds)
                .orderByAsc(PracticeProblem::getProblemOrder)
                .list();
    }

    @Override
    public void addProblems(Long practiceId, List<Long> problemIds) {
        if (problemIds == null || problemIds.isEmpty()) {
            return;
        }
        Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(problemIds);
        for (Long problemId : problemIds) {
            if (!basicMap.containsKey(problemId)) {
                throw new BusinessException("题目不存在: " + problemId);
            }
        }
        Set<Long> existingIds = lambdaQuery()
                .eq(PracticeProblem::getPracticeId, practiceId)
                .in(PracticeProblem::getProblemId, problemIds)
                .list()
                .stream()
                .map(PracticeProblem::getProblemId)
                .collect(Collectors.toSet());
        int order = getProblemCount(practiceId);
        List<PracticeProblem> toSave = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long problemId : problemIds) {
            if (existingIds.contains(problemId) || !seen.add(problemId)) {
                continue;
            }
            PracticeProblem practiceProblem = new PracticeProblem();
            practiceProblem.setPracticeId(practiceId);
            practiceProblem.setProblemId(problemId);
            practiceProblem.setProblemOrder(++order);
            toSave.add(practiceProblem);
        }
        if (!toSave.isEmpty()) {
            this.saveBatch(toSave);
        }
    }
    
    @Override
    public void deleteProblem(Long practiceId, Long problemId) {
        QueryWrapper<PracticeProblem> wrapper = new QueryWrapper<>();
        wrapper.eq("practice_id", practiceId);
        wrapper.eq("problem_id", problemId);
        
        if (this.count(wrapper) == 0) {
            throw new BusinessException("题目不在该练习中");
        }
        
        this.baseMapper.delete(wrapper);
    }
    
    @Override
    public void deleteByPracticeId(Long practiceId) {
        QueryWrapper<PracticeProblem> wrapper = new QueryWrapper<>();
        wrapper.eq("practice_id", practiceId);
        this.baseMapper.delete(wrapper);
    }
    
    @Override
    public Integer getProblemCount(Long practiceId) {
        QueryWrapper<PracticeProblem> wrapper = new QueryWrapper<>();
        wrapper.eq("practice_id", practiceId);
        return Math.toIntExact(this.count(wrapper));
    }
}
