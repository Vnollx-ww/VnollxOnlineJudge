package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.annotation.RequirePermission;
import com.example.vnollxonlinejudge.model.base.PermissionCode;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.dto.admin.AdminSaveProblemDTO;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemExampleVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.service.ProblemExampleService;
import com.example.vnollxonlinejudge.service.ProblemService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/problem")
@Validated
public class AdminProblemController {
    private final ProblemService problemService;
    private final ProblemExampleService problemExampleService;

    @Autowired
    public AdminProblemController(ProblemService problemService, ProblemExampleService problemExampleService) {
        this.problemService = problemService;
        this.problemExampleService = problemExampleService;
    }

    @GetMapping("/examples")
    @RequirePermission(PermissionCode.PROBLEM_VIEW)
    public Result<List<ProblemExampleVo>> getProblemExamples(@RequestParam @NotNull Long problemId) {
        return Result.Success(problemExampleService.listByProblemIdForAdmin(problemId), "获取题目样例成功");
    }
    @PostMapping(value ="/create", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission(PermissionCode.PROBLEM_CREATE)
    public Result<ProblemVo> createProblem(
            @Valid @ModelAttribute AdminSaveProblemDTO dto
    ) {
        return Result.Success(problemService.createProblem(dto), "创建题目成功");
    }
    @DeleteMapping("/delete/{id}")
    @RequirePermission(PermissionCode.PROBLEM_DELETE)
    public Result<Void> deleteProblem(@PathVariable @NotNull @Min(1) Long id){
        problemService.deleteProblemByAdmin(id);
        return Result.Success("删除题目成功");
    }
    @PutMapping("/update")
    @RequirePermission(PermissionCode.PROBLEM_UPDATE)
    public Result<ProblemVo> updateProblem(
            @Valid @ModelAttribute AdminSaveProblemDTO dto
    ){
        return Result.Success(problemService.updateProblem(dto), "更新题目信息成功");
    }
    @GetMapping("/count")
    @RequirePermission(PermissionCode.PROBLEM_VIEW)
    public Result<Long> getProblemCount(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String tag) {
        Long problemId = 0L;
        if (keyword != null && !keyword.isEmpty() && keyword.chars().allMatch(Character::isDigit)) {
            problemId = Long.parseLong(keyword);
        }
        return Result.Success(
                problemService.getCount(keyword, problemId, true, tag),
                "获取题目总数成功");
    }

    @GetMapping("/list")
    @RequirePermission(PermissionCode.PROBLEM_VIEW)
    public Result<List<ProblemVo>> getProblemList(
            @RequestParam(required = false) String keyword,
            @RequestParam String offset,
            @RequestParam String size,
            @RequestParam(required = false) String tag) {
        Long problemId = 0L;
        if (keyword != null && !keyword.isEmpty() && keyword.chars().allMatch(Character::isDigit)) {
            problemId = Long.parseLong(keyword);
        }
        return Result.Success(
                problemService.getProblemList(
                        keyword, problemId,
                        Integer.parseInt(offset), Integer.parseInt(size), true, tag),
                "搜索题目成功");
    }
}
