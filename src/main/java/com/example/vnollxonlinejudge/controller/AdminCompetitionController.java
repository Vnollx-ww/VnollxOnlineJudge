package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.annotation.RequirePermission;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.base.PermissionCode;
import com.example.vnollxonlinejudge.model.dto.admin.AdminAddProblemDTO;
import com.example.vnollxonlinejudge.model.dto.admin.AdminBatchAddProblemDTO;
import com.example.vnollxonlinejudge.model.dto.admin.AdminCompetitionTeamDTO;
import com.example.vnollxonlinejudge.model.dto.admin.AdminReorderCompetitionProblemsDTO;
import com.example.vnollxonlinejudge.model.dto.admin.AdminSaveCompetitionDTO;
import com.example.vnollxonlinejudge.model.entity.CompetitionProblem;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionTeamVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.service.CompetitionProblemService;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.service.CompetitionTeamService;
import com.example.vnollxonlinejudge.service.ProblemService;
import jakarta.validation.Valid;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/competition")
@Validated
public class AdminCompetitionController {
    private final CompetitionService competitionService;
    private final CompetitionProblemService competitionProblemService;
    private final CompetitionTeamService competitionTeamService;
    private final ProblemService problemService;
    
    @Autowired
    public AdminCompetitionController(
            CompetitionService competitionService,
            CompetitionProblemService competitionProblemService,
            CompetitionTeamService competitionTeamService,
            ProblemService problemService
    ) {
        this.competitionService = competitionService;
        this.competitionProblemService = competitionProblemService;
        this.competitionTeamService = competitionTeamService;
        this.problemService = problemService;
    }

    @PostMapping("/create")
    @RequirePermission(PermissionCode.COMPETITION_CREATE)
    public Result<CompetitionVo> createCompetition(@RequestBody AdminSaveCompetitionDTO req){
        CompetitionVo competition = competitionService.createCompetition(req.getTitle(),req.getDescription(), req.getBeginTime(), req.getEndTime(), req.getPassword(), req.getNeedPassword(), req.getParticipantType(), req.getRule());
        return Result.Success(competition, "创建比赛成功！！！");
    }
    @GetMapping("/list")
    @RequirePermission(PermissionCode.COMPETITION_VIEW)
    public Result<List<CompetitionVo>> getCompetitionList(
            @RequestParam String pageNum,@RequestParam String pageSize,
            @RequestParam(required = false) String keyword
    ){
        return Result.Success(competitionService.getCompetitionList(Integer.parseInt(pageNum),Integer.parseInt(pageSize),keyword)
                , "获取比赛列表成功！！！");
    }
    @GetMapping("/count")
    @RequirePermission(PermissionCode.COMPETITION_VIEW)
    public Result<Long> getCount(@RequestParam(required = false) String keyword){
        return Result.Success(competitionService.getCount(keyword),"获取比赛总数成功");
    }
    @DeleteMapping("/delete/{id}")
    @RequirePermission(PermissionCode.COMPETITION_DELETE)
    public Result<Void> deleteCompetition(@Valid @PathVariable Long id){
        competitionService.deleteCompetition(id);
        return Result.Success("删除比赛成功");
    }
    @PutMapping("/update")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<CompetitionVo> updateCompetition(@RequestBody AdminSaveCompetitionDTO req){
        CompetitionVo competition = competitionService.updateCompetition(req.getId(),req.getTitle(),req.getDescription(),req.getBeginTime(),req.getEndTime(),req.getPassword(),req.getNeedPassword(), req.getParticipantType(), req.getRule());
        return Result.Success(competition, "修改比赛信息成功");
    }
    @PostMapping("/add/problem")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<ProblemBasicVo>> addProblem(@RequestBody AdminAddProblemDTO req){
        Long competitionId = Long.parseLong(req.getCompetitionId());
        competitionProblemService.addRecord(Long.parseLong(req.getProblemId()), competitionId);
        return Result.Success(getCompetitionProblemBasicList(competitionId), "添加题目至比赛中成功");
    }
    
    @GetMapping("/problems")
    @RequirePermission(PermissionCode.COMPETITION_VIEW)
    public Result<List<ProblemBasicVo>> getAllProblems(){
        List<ProblemBasicVo> problems = problemService.getAllProblemBasicInfo();
        return Result.Success(problems, "获取题目列表成功");
    }
    
    @PostMapping("/add/problems/batch")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<ProblemBasicVo>> batchAddProblems(@RequestBody AdminBatchAddProblemDTO req){
        Long competitionId = Long.parseLong(req.getCompetitionId());
        competitionProblemService.addRecords(competitionId,
                req.getProblemIds().stream().map(Long::parseLong).toList());
        return Result.Success(getCompetitionProblemBasicList(competitionId), "批量添加题目至比赛中成功");
    }
    
    @DeleteMapping("/{competitionId}/problems/{problemId}")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<ProblemBasicVo>> deleteProblemFromCompetition(@PathVariable Long competitionId, @PathVariable Long problemId){
        competitionProblemService.deleteProblemFromCompetition(problemId, competitionId);
        return Result.Success(getCompetitionProblemBasicList(competitionId), "从比赛中删除题目成功");
    }

    @PutMapping("/{competitionId}/problems/order")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<Void> reorderCompetitionProblems(@PathVariable Long competitionId, @RequestBody AdminReorderCompetitionProblemsDTO req){
        competitionProblemService.reorderProblems(competitionId, req.getProblemIds());
        return Result.Success("更新比赛题目顺序成功");
    }
    
    @GetMapping("/{competitionId}/problems")
    @RequirePermission(PermissionCode.COMPETITION_VIEW)
    public Result<List<ProblemBasicVo>> getCompetitionProblems(@PathVariable Long competitionId){
        return Result.Success(getCompetitionProblemBasicList(competitionId), "获取比赛题目列表成功");
    }

    private List<ProblemBasicVo> getCompetitionProblemBasicList(Long competitionId) {
        List<CompetitionProblem> competitionProblems = competitionProblemService.getProblemList(competitionId);
        Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(
                competitionProblems.stream().map(CompetitionProblem::getProblemId).toList());
        return competitionProblems.stream()
                .map(cp -> {
                    ProblemBasicVo basic = basicMap.get(cp.getProblemId());
                    if (basic == null) {
                        throw new BusinessException("题目不存在或已被删除");
                    }
                    return basic;
                })
                .toList();
    }

    @GetMapping("/{competitionId}/teams")
    @RequirePermission(PermissionCode.COMPETITION_VIEW)
    public Result<List<CompetitionTeamVo>> getCompetitionTeams(@PathVariable Long competitionId){
        return Result.Success(competitionTeamService.getTeams(competitionId), "获取比赛队伍列表成功");
    }

    @PostMapping("/{competitionId}/teams")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<CompetitionTeamVo>> saveCompetitionTeam(@PathVariable Long competitionId, @RequestBody AdminCompetitionTeamDTO req){
        req.setCompetitionId(competitionId);
        competitionTeamService.saveTeam(req);
        return Result.Success(competitionTeamService.getTeams(competitionId), "保存比赛队伍成功");
    }

    @PostMapping("/{competitionId}/teams/import")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<CompetitionTeamVo>> importCompetitionTeams(@PathVariable Long competitionId, @RequestBody List<AdminCompetitionTeamDTO> req){
        competitionTeamService.importTeams(competitionId, req);
        return Result.Success(competitionTeamService.getTeams(competitionId), "导入比赛队伍成功");
    }

    @PostMapping("/{competitionId}/teams/import/excel")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<List<CompetitionTeamVo>> importCompetitionTeamsExcel(@PathVariable Long competitionId, @RequestParam("file") MultipartFile file){
        competitionTeamService.importTeamsFromExcel(competitionId, file);
        return Result.Success(competitionTeamService.getTeams(competitionId), "Excel 导入比赛队伍成功");
    }

    @DeleteMapping("/teams/{teamId}")
    @RequirePermission(PermissionCode.COMPETITION_UPDATE)
    public Result<Void> deleteCompetitionTeam(@PathVariable Long teamId){
        competitionTeamService.deleteTeam(teamId);
        return Result.Success("删除比赛队伍成功");
    }
}
