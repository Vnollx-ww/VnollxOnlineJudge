package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.annotation.RequirePermission;
import com.example.vnollxonlinejudge.model.base.PermissionCode;
import com.example.vnollxonlinejudge.model.dto.solve.CreateSolveDTO;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.vo.solve.SolveVo;
import com.example.vnollxonlinejudge.service.SolveService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/solve")
public class AdminSolveController {
    
    private final SolveService solveService;
    
    @Autowired
    public AdminSolveController(SolveService solveService) {
        this.solveService = solveService;
    }
    
    @GetMapping("/list")
    @RequirePermission(PermissionCode.SOLVE_VIEW)
    public Result<List<SolveVo>> getAllSolvesForAdmin(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        List<SolveVo> solves = solveService.getAllSolvesForAdmin(page, size, keyword, status);
        return Result.Success(solves, "获取题解列表成功");
    }
    
    @GetMapping("/{id}")
    @RequirePermission(PermissionCode.SOLVE_VIEW)
    public Result<SolveVo> getSolveById(@PathVariable Long id) {
        SolveVo solve = solveService.getSolve(id);
        return Result.Success(solve, "获取题解详情成功");
    }
    
    @PostMapping
    @RequirePermission(PermissionCode.SOLVE_CREATE)
    public Result<SolveVo> createSolve(@RequestBody CreateSolveDTO req) {
        SolveVo solve = solveService.createSolveForAdmin(
                req.getContent(),
                req.getName(),
                Long.parseLong(req.getProblemId()),
                req.getTitle(),
                req.getProblemName()
        );
        return Result.Success(solve, "创建题解成功");
    }
    
    @PutMapping("/{id}")
    @RequirePermission(PermissionCode.SOLVE_UPDATE)
    public Result<SolveVo> updateSolve(@PathVariable Long id, @RequestBody CreateSolveDTO req) {
        SolveVo solve = solveService.updateSolve(
                id,
                req.getContent(),
                req.getName(),
                Long.parseLong(req.getProblemId()),
                req.getTitle(),
                req.getProblemName()
        );
        return Result.Success(solve, "更新题解成功");
    }
    
    @PutMapping("/{id}/status")
    @RequirePermission(PermissionCode.SOLVE_AUDIT)
    public Result<SolveVo> updateSolveStatus(@PathVariable Long id, @RequestParam Integer status) {
        SolveVo solve = solveService.updateSolveStatus(id, status);
        String message = status == 1 ? "题解审核通过" : status == 2 ? "题解审核不通过" : "题解状态更新";
        return Result.Success(solve, message);
    }
    
    @DeleteMapping("/{id}")
    @RequirePermission(PermissionCode.SOLVE_DELETE)
    public Result<Void> deleteSolve(@PathVariable Long id) {
        solveService.deleteSolve(id);
        return Result.Success("删除题解成功");
    }
    
    @GetMapping("/count")
    @RequirePermission(PermissionCode.SOLVE_VIEW)
    public Result<Long> getSolveCount(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        Long count = solveService.getSolveCount(keyword, status);
        return Result.Success(count, "获取题解数量成功");
    }
}
