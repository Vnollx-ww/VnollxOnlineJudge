package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.submission.SubmissionVo;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import com.example.vnollxonlinejudge.model.result.Result;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/submission")
public class SubmissionController {
    private final SubmissionService submissionService;
    private final CompetitionAccessService competitionAccessService;

    @Autowired
    public SubmissionController(SubmissionService submissionService,
                                CompetitionAccessService competitionAccessService) {
        this.submissionService = submissionService;
        this.competitionAccessService = competitionAccessService;
    }

    @GetMapping("/get")
    public Result<SubmissionVo> getSubmissionById(@RequestParam String id){
        return Result.Success(
                submissionService.getSubmissionById(Long.parseLong(id), UserContextHolder.getCurrentUserId()),
                "获取提交记录成功");
    }
    @GetMapping("/list")
    public Result<List<SubmissionVo>> getSubmissionList(
             SubmissionQuery submissionQuery
    ){
        return Result.Success(
                submissionService.getSubmissionList(submissionQuery, UserContextHolder.getCurrentUserId())
        ,"获取提交记录列表成功");
    }
    @GetMapping("/count")
    public Result<Long> getSubmissionCount(
             SubmissionQuery submissionQuery
    ){
        return Result.Success(
                submissionService.getCount(submissionQuery, UserContextHolder.getCurrentUserId()),
                "获取提交记录列表成功");
    }

    /** OI：恢复当前用户（团队赛为所属队伍）在本题保存的代码。 */
    @GetMapping("/oi-code")
    public Result<Map<String, String>> getOiCode(@RequestParam Long competitionId,
                                                 @RequestParam Long problemId) {
        Long userId = UserContextHolder.getCurrentUserId();
        competitionAccessService.requireAccess(competitionId, userId);
        Submission submission = submissionService.getOiSubmissionForUser(competitionId, problemId, userId);
        if (submission == null) {
            return Result.Success(Map.of(), "暂无保存的代码");
        }
        return Result.Success(Map.of(
                "code", submission.getCode() == null ? "" : submission.getCode(),
                "language", submission.getLanguage() == null ? "" : submission.getLanguage(),
                "status", submission.getStatus() == null ? "" : submission.getStatus()
        ), "获取保存的代码成功");
    }
}
