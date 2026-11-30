package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.annotation.RateLimit;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.dto.competition.ConfirmPasswordDTO;
import com.example.vnollxonlinejudge.model.dto.competition.GetCompetitionStatusDTO;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionRanklistVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemBriefVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.CompetitionProblemService;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.service.CompetitionUserService;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import lombok.Setter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.example.vnollxonlinejudge.utils.UserContextHolder;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/competition")
public class CompetitionController {
    private final CompetitionService competitionService;
    private final CompetitionUserService competitionUserService;
    private final ProblemService problemService;
    private final CompetitionAccessService competitionAccessService;
    private final CompetitionProblemService competitionProblemService;

    @Autowired
    public CompetitionController(
            CompetitionService competitionService,
            ProblemService problemService,
            CompetitionUserService competitionUserService,
            CompetitionAccessService competitionAccessService,
            CompetitionProblemService competitionProblemService
    ) {
        this.competitionService = competitionService;
        this.problemService = problemService;
        this.competitionUserService = competitionUserService;
        this.competitionAccessService = competitionAccessService;
        this.competitionProblemService = competitionProblemService;
    }

    @GetMapping("/list")
    public Result<List<CompetitionVo>> getCompetitionList(){

        return Result.Success(competitionService.getCompetitionList(0,0,null)
                , "获取比赛列表成功！！！");
    }
    @GetMapping("/{id}")
    public Result<CompetitionVo> getCompetitionById(@PathVariable Long id){
        return Result.Success(competitionService.getCompetitionById(id), "获取比赛详情成功");
    }
    @GetMapping("/{id}/participation")
    public Result<Void> checkParticipation(@PathVariable Long id) {
        Long userId = UserContextHolder.getCurrentUserId();
        competitionService.checkParticipation(id, userId);
        return Result.Success("允许参加比赛");
    }
    @GetMapping("/problem-detail")
    public Result<ProblemVo> getProblemDetail(@RequestParam Long competitionId, @RequestParam Long problemId) {
        Competition competition = competitionAccessService.requireAccess(competitionId, UserContextHolder.getCurrentUserId());
        assertCompetitionStarted(competition);
        if (!competitionProblemService.exists(competitionId, problemId)) {
            throw new BusinessException("题目不存在或不属于该比赛");
        }
        ProblemVo problem = problemService.getProblemInfo(problemId, competitionId, null);
        if (problem == null) {
            throw new BusinessException("题目不存在或不属于该比赛");
        }
        return Result.Success(problem, "获取比赛题目成功");
    }

    @GetMapping("/list-problem")
    public Result<List<CompetitionProblemBriefVo>> getProblemList(@RequestParam String id) {
        Long userId = UserContextHolder.getCurrentUserId();
        Long competitionId = Long.parseLong(id);
        Competition competition = competitionAccessService.requireAccess(competitionId, userId);
        assertCompetitionStarted(competition);
        return Result.Success(
                competitionService.getProblemList(competitionId, userId),
                "获取比赛题目列表成功");
    }

    private void assertCompetitionStarted(Competition competition) {
        if (competition == null) {
            return;
        }
        LocalDateTime begin = DateTimeUtils.parseOrNull(competition.getBeginTime());
        if (begin != null && LocalDateTime.now(DateTimeUtils.BEIJING_ZONE).isBefore(begin)) {
            throw new BusinessException("比赛尚未开始，请遵守规则");
        }
    }
    @GetMapping("/list-user")
    public Result<List<UserVo>> getUserList(@RequestParam String id){
        Long competitionId = Long.parseLong(id);
        competitionAccessService.requireAccess(competitionId, UserContextHolder.getCurrentUserId());
        return Result.Success(competitionService.getUserList(competitionId)
                ,"获取比赛用户列表成功");
    }
    @GetMapping("/ranklist-detail")
    public Result<CompetitionRanklistVo> getRanklist(@RequestParam String id){
        Long competitionId = Long.parseLong(id);
        competitionAccessService.requireAccess(competitionId, UserContextHolder.getCurrentUserId());
        return Result.Success(competitionService.getRanklist(competitionId)
                ,"获取比赛排行榜成功");
    }
    @GetMapping("/ranklist-submissions")
    public Result<List<CompetitionRanklistVo.SubmissionRankVo>> getRanklistSubmissions(@RequestParam String id, @RequestParam String userId){
        Long competitionId = Long.parseLong(id);
        competitionAccessService.requireAccess(competitionId, UserContextHolder.getCurrentUserId());
        return Result.Success(competitionService.getRanklistSubmissions(competitionId, Long.parseLong(userId))
                ,"获取比赛排行榜提交详情成功");
    }
    @PostMapping("/confirm")
    @RateLimit(key = "competition:confirm", time = 60, count = 5,
            limitType = RateLimit.LimitType.USER, message = "密码错误次数过多，请稍后再试")
    public Result<Void> confirmPassword(@RequestBody ConfirmPasswordDTO req){
        Long userId = UserContextHolder.getCurrentUserId();
        competitionAccessService.confirm(Long.parseLong(req.getId()), req.getPassword(), userId);
        return Result.Success("密码正确，欢迎进入比赛");
    }
    @GetMapping("/{id}/access")
    public Result<Boolean> hasAccess(@PathVariable Long id) {
        return Result.Success(
                competitionAccessService.hasAccess(id, UserContextHolder.getCurrentUserId()),
                "获取比赛访问状态成功");
    }
    @PostMapping("/judgeIsOpen")
    public Result<Void> judgeIsOpenById(@RequestBody GetCompetitionStatusDTO req){
        competitionService.judgeIsOpenById(DateTimeUtils.nowString(), Long.parseLong(req.getId()));
        return Result.Success("比赛开放中");
    }
    @PostMapping("/judgeIsEnd")
    public Result<Void> judgeIsEndById(@RequestBody GetCompetitionStatusDTO req){
        competitionService.judgeIsEndById(DateTimeUtils.nowString(), Long.parseLong(req.getId()));
        return Result.Success("比赛开放中");
    }
    @PostMapping("/{competitionId}/finish")
    public Result<Void> finishCompetition(@PathVariable Long competitionId){
        Long userId = UserContextHolder.getCurrentUserId();
        competitionUserService.finishCompetition(competitionId, userId);
        return Result.Success("已结束比赛，无法再次提交");
    }
    @GetMapping("/{competitionId}/finish/status")
    public Result<Boolean> getFinishStatus(@PathVariable Long competitionId){
        Long userId = UserContextHolder.getCurrentUserId();
        return Result.Success(competitionUserService.hasFinishedCompetition(competitionId, userId), "获取个人比赛结束状态成功");
    }
    @GetMapping("/count")
    public Result<Long> getCompetitionCount(){
        return Result.Success(competitionService.getCompetitionCount(),"获取比赛数量成功");
    }
 }
