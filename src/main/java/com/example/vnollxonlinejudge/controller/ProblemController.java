package com.example.vnollxonlinejudge.controller;

import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.example.vnollxonlinejudge.filter.BloomFilter;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.service.CompetitionProblemService;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.utils.UrlDecodedUtil;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.checkerframework.checker.units.qual.N;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import com.example.vnollxonlinejudge.model.result.Result;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/problem")
public class ProblemController {
    private static final Logger logger = LoggerFactory.getLogger(ProblemController.class);
    private final ProblemService problemService;
    private final CompetitionProblemService competitionProblemService;
    private final BloomFilter bloomFilter;

    @Autowired
    public ProblemController(
            ProblemService problemService,
            CompetitionProblemService competitionProblemService,
            BloomFilter bloomFilter
    ) {
        this.bloomFilter = bloomFilter;
        this.problemService = problemService;
        this.competitionProblemService = competitionProblemService;
    }
    @GetMapping("/get")
    public Result<ProblemVo> getProblemById(@RequestParam(required = false) String id,@RequestParam(required = false) String name){
        Long problemId=null;
        if (StringUtils.isNotBlank(id)){
            try {
                problemId = Long.parseLong(id);
            } catch (NumberFormatException e) {
                throw new BusinessException("题目ID不合法");
            }
        }
        // 解码URL编码
        String decodedName = UrlDecodedUtil.decodedUrl(name);
        if (problemId == null && !StringUtils.isNotBlank(decodedName)) {
            throw new BusinessException("请提供题目ID或名称");
        }
        ProblemVo problem = problemService.getProblemInfo(problemId, 0L, decodedName);
        if (!UserContextHolder.isAdmin()) {
            if (!Boolean.TRUE.equals(problem.getOpen())) {
                throw new BusinessException("题目不存在或未开放");
            }
            competitionProblemService.assertProblemVisible(problem.getId(), UserContextHolder.getCurrentUserId());
        }
        return Result.Success(problem, "获取题目信息成功");
    }
    @GetMapping("/tags")
    public Result<List<String>> getTags(@RequestParam Long problemId){

        return Result.Success(problemService.getTagNames(problemId),"获取题目标签成功");
    }
    @GetMapping("/list")
    public Result<List<ProblemVo>> getProblemList(
            @RequestParam(required = false) String keyword,
            @RequestParam String offset,
            @RequestParam String size,
            @RequestParam(required = false) List<String> tags){
        if(keyword != null && !keyword.isEmpty() && keyword.matches("^-?\\d+$")){
            return Result.Success(
                    problemService.getProblemList(
                            keyword,Long.parseLong(keyword),
                            Integer.parseInt(offset),Integer.parseInt(size),false,tags
                    )
            ,"搜索题目成功");
        }else{
            return Result.Success(
                    problemService.getProblemList(
                            keyword,0L,Integer.parseInt(offset),Integer.parseInt(size),false,tags
                    )
                    ,"搜索题目成功");
        }
    }
    @GetMapping("/count")
    public Result<Long> getCount(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) List<String> tags){
        if(keyword != null && !keyword.isEmpty() &&  keyword.matches("^-?\\d+$")){
            return Result.Success(
                    problemService.getCount(keyword,Long.parseLong(keyword),false,tags)
                    ,"获取关键字题目总数成功");
        }else{
            return Result.Success(
                    problemService.getCount(keyword,0L,false,tags)
                    ,"获取关键字题目总数成功");
        }
    }
}
