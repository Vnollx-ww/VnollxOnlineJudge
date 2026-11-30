package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.annotation.RequirePermission;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.base.PermissionCode;
import com.example.vnollxonlinejudge.model.dto.admin.AdminAddPracticeProblemDTO;
import com.example.vnollxonlinejudge.model.dto.admin.AdminSavePracticeDTO;
import com.example.vnollxonlinejudge.model.entity.PracticeProblem;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.vo.practice.PracticeVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.service.PracticeProblemService;
import com.example.vnollxonlinejudge.service.PracticeService;
import com.example.vnollxonlinejudge.service.ProblemService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/admin/practice")
@Validated
public class AdminPracticeController {
    
    private final PracticeService practiceService;
    private final PracticeProblemService practiceProblemService;
    private final ProblemService problemService;
    
    @Autowired
    public AdminPracticeController(
            PracticeService practiceService,
            PracticeProblemService practiceProblemService,
            ProblemService problemService
    ) {
        this.practiceService = practiceService;
        this.practiceProblemService = practiceProblemService;
        this.problemService = problemService;
    }
    
    @PostMapping("/create")
    @RequirePermission(PermissionCode.PRACTICE_CREATE)
    public Result<PracticeVo> createPractice(@RequestBody AdminSavePracticeDTO req) {
        PracticeVo practice = practiceService.createPractice(req.getTitle(), req.getDescription(), req.getIsPublic());
        return Result.Success(practice, "创建练习成功");
    }
    
    @GetMapping("/list")
    @RequirePermission(PermissionCode.PRACTICE_VIEW)
    public Result<List<PracticeVo>> getPracticeList(
            @RequestParam String pageNum,
            @RequestParam String pageSize,
            @RequestParam(required = false) String keyword
    ) {
        return Result.Success(
                practiceService.getPracticeList(Integer.parseInt(pageNum), Integer.parseInt(pageSize), keyword),
                "获取练习列表成功"
        );
    }
    
    @GetMapping("/count")
    @RequirePermission(PermissionCode.PRACTICE_VIEW)
    public Result<Long> getCount(@RequestParam(required = false) String keyword) {
        return Result.Success(practiceService.getCount(keyword), "获取练习总数成功");
    }
    
    @DeleteMapping("/delete/{id}")
    @RequirePermission(PermissionCode.PRACTICE_DELETE)
    public Result<Void> deletePractice(@Valid @PathVariable Long id) {
        practiceService.deletePractice(id);
        return Result.Success("删除练习成功");
    }
    
    @PutMapping("/update")
    @RequirePermission(PermissionCode.PRACTICE_UPDATE)
    public Result<PracticeVo> updatePractice(@RequestBody AdminSavePracticeDTO req) {
        PracticeVo practice = practiceService.updatePractice(req.getId(), req.getTitle(), req.getDescription(), req.getIsPublic());
        return Result.Success(practice, "修改练习信息成功");
    }
    
    @GetMapping("/problems")
    @RequirePermission(PermissionCode.PRACTICE_VIEW)
    public Result<List<ProblemBasicVo>> getAllProblems() {
        List<ProblemBasicVo> problems = problemService.getAllProblemBasicInfo();
        return Result.Success(problems, "获取题目列表成功");
    }
    
    @PostMapping("/add/problems")
    @RequirePermission(PermissionCode.PRACTICE_UPDATE)
    public Result<List<ProblemBasicVo>> addProblems(@RequestBody AdminAddPracticeProblemDTO req) {
        Long practiceId = Long.parseLong(req.getPracticeId());
        List<Long> problemIds = req.getProblemIds().stream()
                .map(Long::parseLong)
                .collect(Collectors.toList());
        practiceProblemService.addProblems(practiceId, problemIds);
        return Result.Success(getPracticeProblemBasicList(practiceId), "添加题目至练习成功");
    }
    
    @DeleteMapping("/{practiceId}/problems/{problemId}")
    @RequirePermission(PermissionCode.PRACTICE_UPDATE)
    public Result<List<ProblemBasicVo>> deleteProblemFromPractice(@PathVariable Long practiceId, @PathVariable Long problemId) {
        practiceProblemService.deleteProblem(practiceId, problemId);
        return Result.Success(getPracticeProblemBasicList(practiceId), "从练习中删除题目成功");
    }
    
    @GetMapping("/{practiceId}/problems")
    @RequirePermission(PermissionCode.PRACTICE_VIEW)
    public Result<List<ProblemBasicVo>> getPracticeProblems(@PathVariable Long practiceId) {
        return Result.Success(getPracticeProblemBasicList(practiceId), "获取练习题目列表成功");
    }

    private List<ProblemBasicVo> getPracticeProblemBasicList(Long practiceId) {
        List<PracticeProblem> practiceProblems = practiceProblemService.getProblemList(practiceId);
        Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(
                practiceProblems.stream().map(PracticeProblem::getProblemId).toList());
        return practiceProblems.stream()
                .map(pp -> {
                    ProblemBasicVo basic = basicMap.get(pp.getProblemId());
                    if (basic == null) {
                        throw new BusinessException("题目不存在或已被删除");
                    }
                    return basic;
                })
                .toList();
    }
}
