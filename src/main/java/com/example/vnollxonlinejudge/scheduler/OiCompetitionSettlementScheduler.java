package com.example.vnollxonlinejudge.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.producer.JudgeProducer;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * OI 赛后结算：比赛结束后把 status='已保存' 的代码逐条切换为“等待评测”并投递 MQ。
 * 同一条提交用状态 CAS 防止多实例重复投递；发送失败会回滚为“已保存”等待下一轮。
 * 每轮按批发处理，题目限制一次性批量加载，避免逐条查询和一次性加载全部代码。
 */
@Component
public class OiCompetitionSettlementScheduler {

    private static final Logger logger = LoggerFactory.getLogger(OiCompetitionSettlementScheduler.class);

    private static final String STATUS_SAVED = "已保存";
    private static final String STATUS_WAITING = "等待评测";
    private static final int SETTLE_BATCH_SIZE = 200;

    private final CompetitionMapper competitionMapper;
    private final SubmissionMapper submissionMapper;
    private final ProblemService problemService;
    private final JudgeProducer judgeProducer;

    public OiCompetitionSettlementScheduler(CompetitionMapper competitionMapper,
                                            SubmissionMapper submissionMapper,
                                            ProblemService problemService,
                                            JudgeProducer judgeProducer) {
        this.competitionMapper = competitionMapper;
        this.submissionMapper = submissionMapper;
        this.problemService = problemService;
        this.judgeProducer = judgeProducer;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void settleOiCompetitions() {
        String now = DateTimeUtils.nowString();
        List<Competition> competitions = competitionMapper.selectList(new QueryWrapper<Competition>()
                .eq("rule", "OI")
                .eq("is_settled", false)
                .le("end_time", now));
        if (competitions == null || competitions.isEmpty()) {
            return;
        }
        for (Competition competition : competitions) {
            settleCompetition(competition);
        }
    }

    private void settleCompetition(Competition competition) {
        List<Submission> saved = loadSavedBatch(competition.getId());
        if (saved == null || saved.isEmpty()) {
            markSettled(competition.getId());
            return;
        }
        Set<Long> problemIds = saved.stream()
                .map(Submission::getProblemId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Problem> problemLimits = problemService.getProblemLimitMap(problemIds);
        boolean failed = false;
        for (Submission submission : saved) {
            if (!dispatch(competition.getId(), submission, problemLimits)) {
                failed = true;
            }
        }
        // 本批全部投递成功且已无剩余保存记录时才置为已结算；否则下一轮继续
        if (!failed && countSaved(competition.getId()) == 0) {
            markSettled(competition.getId());
        }
    }

    private List<Submission> loadSavedBatch(Long competitionId) {
        QueryWrapper<Submission> wrapper = new QueryWrapper<>();
        wrapper.eq("competition_id", competitionId)
                .eq("status", STATUS_SAVED)
                .select("id", "competition_id", "problem_id", "user_id", "team_id",
                        "language", "code", "create_time", "snowflake_id")
                .orderByAsc("id")
                .last("LIMIT " + SETTLE_BATCH_SIZE);
        return submissionMapper.selectList(wrapper);
    }

    private long countSaved(Long competitionId) {
        return submissionMapper.selectCount(new QueryWrapper<Submission>()
                .eq("competition_id", competitionId)
                .eq("status", STATUS_SAVED));
    }

    private boolean dispatch(Long competitionId, Submission submission, Map<Long, Problem> problemLimits) {
        Problem problem = submission.getProblemId() == null ? null : problemLimits.get(submission.getProblemId());
        if (problem == null || submission.getSnowflakeId() == null) {
            logger.error("OI 结算跳过异常提交: submissionId={}, problemId={}, snowflakeId={}",
                    submission.getId(), submission.getProblemId(), submission.getSnowflakeId());
            return false;
        }
        int updated = submissionMapper.update(null, new UpdateWrapper<Submission>()
                .eq("id", submission.getId())
                .eq("status", STATUS_SAVED)
                .set("status", STATUS_WAITING)
                .set("time", 0)
                .set("memory", 0)
                .set("error_info", null)
                .set("pass_count", null)
                .set("test_count", null)
                .set("queue_ahead", null));
        if (updated == 0) {
            return true;
        }
        long timeLimit = problem.getTimeLimit() == null ? 1000L : problem.getTimeLimit().longValue();
        long memoryLimit = problem.getMemoryLimit() == null ? 256L : problem.getMemoryLimit().longValue();
        JudgeInfo judgeInfo = JudgeInfo.builder()
                .code(submission.getCode())
                .language(toJudgeLanguage(submission.getLanguage()))
                .time(timeLimit)
                .memory(memoryLimit)
                .competitionId(competitionId)
                .userId(submission.getUserId())
                .teamId(submission.getTeamId())
                .problemId(submission.getProblemId())
                .createTime(submission.getCreateTime())
                .snowflakeId(submission.getSnowflakeId())
                .oiSettlement(true)
                .build();
        try {
            judgeProducer.sendJudge(1, judgeInfo);
            return true;
        } catch (Exception e) {
            logger.error("OI 结算投递失败，回滚为已保存: submissionId={}", submission.getId(), e);
            submissionMapper.update(null, new UpdateWrapper<Submission>()
                    .eq("id", submission.getId())
                    .eq("status", STATUS_WAITING)
                    .set("status", STATUS_SAVED));
            return false;
        }
    }

    private void markSettled(Long competitionId) {
        competitionMapper.update(null, new LambdaUpdateWrapper<Competition>()
                .eq(Competition::getId, competitionId)
                .eq(Competition::getIsSettled, false)
                .set(Competition::getIsSettled, true));
        // 截止瞬间仍可能有代码落库：置位后复查，存在未结算代码则回退，下一轮继续
        if (countSaved(competitionId) > 0) {
            competitionMapper.update(null, new LambdaUpdateWrapper<Competition>()
                    .eq(Competition::getId, competitionId)
                    .eq(Competition::getIsSettled, true)
                    .set(Competition::getIsSettled, false));
        }
    }

    private String toJudgeLanguage(String displayLanguage) {
        if (displayLanguage == null) {
            return "cpp";
        }
        return switch (displayLanguage) {
            case "Java" -> "java";
            case "Python" -> "python";
            case "Golang" -> "go";
            case "JavaScript" -> "javascript";
            default -> "cpp";
        };
    }
}
