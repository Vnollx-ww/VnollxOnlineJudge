package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.model.entity.ProblemTag;
import com.example.vnollxonlinejudge.mapper.ProblemTagMapper;
import com.example.vnollxonlinejudge.service.ProblemTagService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
@Service
public class ProblemTagServiceImpl extends ServiceImpl<ProblemTagMapper, ProblemTag> implements ProblemTagService {
    @Override
    public List<String> getTagNames(Long problemId) {
        QueryWrapper<ProblemTag> wrapper = new QueryWrapper<>();
        wrapper.eq("problem_id", problemId).select("tag_name");
        List<ProblemTag> problemTags = this.baseMapper.selectList(wrapper);

        // 将 ProblemTag 列表转换为 String 列表
        return problemTags.stream()
                .map(ProblemTag::getTagName)
                .collect(Collectors.toList());
    }

    @Override
    public Map<Long, List<String>> getTagNamesByProblemIds(Collection<Long> problemIds) {
        if (problemIds == null || problemIds.isEmpty()) {
            return Map.of();
        }
        QueryWrapper<ProblemTag> wrapper = new QueryWrapper<>();
        wrapper.in("problem_id", problemIds).select("problem_id", "tag_name");
        return this.baseMapper.selectList(wrapper).stream()
                .collect(Collectors.groupingBy(
                        ProblemTag::getProblemId,
                        Collectors.mapping(ProblemTag::getTagName, Collectors.toList())));
    }

    @Override
    public void deleteRelated(String name) {
        QueryWrapper<ProblemTag> wrapper=new QueryWrapper<>();
        wrapper.eq("tag_name",name);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public void deleteTagByProblem(Long problemId) {
        QueryWrapper<ProblemTag> wrapper=new QueryWrapper<>();
        wrapper.eq("problem_id",problemId);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public void addRelated(String name, Long problemId) {
        ProblemTag problemTag=new ProblemTag();
        problemTag.setProblemId(problemId);
        problemTag.setTagName(name);
        this.save(problemTag);
    }

    @Override
    @Transactional
    public void addRelatedTags(List<String> names, Long problemId) {
        List<ProblemTag> problemTags = names.stream()
                .map(name -> {
                    ProblemTag tag = new ProblemTag();
                    tag.setProblemId(problemId);
                    tag.setTagName(name);
                    return tag;
                })
                .collect(Collectors.toList());

        this.saveBatch(problemTags);
    }

    @Override
    public List<Long> getProblemByTag(String name) {
        QueryWrapper<ProblemTag> wrapper=new QueryWrapper<>();
        wrapper.eq("tag_name",name);
        return this.list(wrapper).stream()
                .map(ProblemTag::getProblemId)
                .collect(Collectors.toList());
    }
}
