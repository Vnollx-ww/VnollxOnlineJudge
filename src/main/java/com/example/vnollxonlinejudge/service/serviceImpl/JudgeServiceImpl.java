package com.example.vnollxonlinejudge.service.serviceImpl;

import com.example.vnollxonlinejudge.judge.JudgeStatusDescriber;
import com.example.vnollxonlinejudge.judge.SampleRunRequest;
import com.example.vnollxonlinejudge.judge.engine.JudgeEngine;
import com.example.vnollxonlinejudge.model.base.RoleCode;
import com.example.vnollxonlinejudge.model.dto.judge.SubmitCodeDTO;
import com.example.vnollxonlinejudge.model.dto.judge.TestCodeDTO;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.entity.CompetitionTeam;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.result.RunResult;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.judge.JudgeResultVO;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.CompetitionProblemService;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.service.CompetitionTeamService;
import com.example.vnollxonlinejudge.service.CompetitionUserService;
import com.example.vnollxonlinejudge.producer.JudgeProducer;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.service.JudgeService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.service.UserService;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import com.example.vnollxonlinejudge.utils.SnowflakeIdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class JudgeServiceImpl implements JudgeService {
    private static final Logger logger = LoggerFactory.getLogger(JudgeServiceImpl.class);
    private final JudgeProducer judgeProducer;
    private final JudgeEngine judgeEngine;
    private final SubmissionService submissionService;
    private final CompetitionUserService competitionUserService;
    private final CompetitionService competitionService;
    private final CompetitionTeamService competitionTeamService;
    private final CompetitionAccessService competitionAccessService;
    private final CompetitionProblemService competitionProblemService;
    private final ProblemService problemService;
    private final UserService userService;
    private static final SnowflakeIdGenerator gen =
            new SnowflakeIdGenerator(SnowflakeIdGenerator.defaultMachineId());
    @Autowired
    public JudgeServiceImpl(
            JudgeProducer judgeProducer,
            JudgeEngine judgeEngine,
            SubmissionService submissionService,
            CompetitionUserService competitionUserService,
            CompetitionService competitionService,
            CompetitionTeamService competitionTeamService,
            CompetitionAccessService competitionAccessService,
            CompetitionProblemService competitionProblemService,
            ProblemService problemService,
            UserService userService
    ) {
        this.judgeProducer=judgeProducer;
        this.judgeEngine=judgeEngine;
        this.submissionService=submissionService;
        this.competitionUserService=competitionUserService;
        this.competitionService=competitionService;
        this.competitionTeamService=competitionTeamService;
        this.competitionAccessService=competitionAccessService;
        this.competitionProblemService=competitionProblemService;
        this.problemService=problemService;
        this.userService=userService;
    }
    @Override
    public JudgeResultVO judgeSubmission(SubmitCodeDTO req, Long userId) {
        Long competitionId = parseOptionalLong(req.getCompetitionId(), "比赛");
        if (competitionId == null) {
            competitionId = 0L;
        }
        if (competitionId < 0) {
            throw new BusinessException("比赛参数不合法");
        }
        Long problemId = parseOptionalLong(req.getProblemId(), "题目");
        if (problemId == null || problemId <= 0) {
            throw new BusinessException("题目参数不合法");
        }
        String createTime = DateTimeUtils.nowString();
        CompetitionVo competition = null;
        if (competitionId > 0) {
            competitionAccessService.requireAccess(competitionId, userId);
            if (!competitionProblemService.exists(competitionId, problemId)) {
                throw new BusinessException("题目不属于该比赛");
            }
            competition = competitionService.getCompetitionById(competitionId);
            competitionService.judgeIsOpenById(createTime, competitionId);
            if (competitionUserService.hasFinishedCompetition(competitionId, userId)) {
                throw new BusinessException("你已确认结束本场比赛，无法再次提交");
            }
        }

        User user = userService.getUserEntityById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // 评测限制与展示名均以服务端数据为准，不信任前端传入
        Problem problem = problemService.getProblemLimits(problemId);
        if (problem == null) {
            throw new BusinessException("题目不存在或已被删除");
        }
        Long timeLimit = problem.getTimeLimit() != null ? problem.getTimeLimit().longValue() : 1000L;
        Long memoryLimit = problem.getMemoryLimit() != null ? problem.getMemoryLimit().longValue() : 256L;
        Long teamId = resolveTeamId(competitionId, userId, competition);
        if (competition != null && "OI".equalsIgnoreCase(competition.getRule())) {
            Submission oiSubmission = Submission.builder()
                    .code(req.getCode())
                    .language(submissionService.normalizeLanguage(req.getOption()))
                    .problemName(problem.getTitle())
                    .problemId(problemId)
                    .competitionId(competitionId)
                    .userId(userId)
                    .teamId(teamId)
                    .createTime(createTime)
                    .userName(user.getName())
                    .status("已保存")
                    .time(0L)
                    .memory(0L)
                    .snowflakeId(gen.nextId())
                    .build();
            submissionService.saveOiSubmission(oiSubmission);
            competitionUserService.createRecord(competitionId, userId, user.getName());
            JudgeResultVO saved = new JudgeResultVO();
            saved.setSnowflakeId(oiSubmission.getSnowflakeId());
            saved.setStatus("已保存");
            saved.setDescription("代码已保存，比赛结束后统一评测");
            return saved;
        }
        Long snowflakeId = gen.nextId();
        JudgeInfo judgeInfo=JudgeInfo.builder()
                .code(req.getCode())
                .language(req.getOption())
                .time(timeLimit)
                .memory(memoryLimit)
                .competitionId(competitionId)
                .userId(userId)
                .teamId(teamId)
                .problemId(problemId)
                .createTime(createTime)
                .snowflakeId(snowflakeId)
                .ioi(competition != null && "IOI".equalsIgnoreCase(competition.getRule()))
                .build();

        Submission submission = Submission.builder()
                .code(judgeInfo.getCode())
                .language(judgeInfo.getLanguage())
                .problemName(problem.getTitle())
                .problemId(judgeInfo.getProblemId())
                .competitionId(judgeInfo.getCompetitionId())
                .userId(judgeInfo.getUserId())
                .teamId(judgeInfo.getTeamId())
                .createTime(judgeInfo.getCreateTime())
                .userName(user.getName())
                .status("等待评测")
                .time(0L) // 初始时间
                .memory(0L) // 初始内存
                .snowflakeId(snowflakeId)
                .build();

        submissionService.addSubmission(submission);
        // addSubmission 已基于 DB 计算并写入 queueAhead，复用同一份快照保证响应/列表/详情三处口径一致
        Integer queueAhead = submission.getQueueAhead();
        try {
            int priority = 1;
            judgeProducer.sendJudge(priority, judgeInfo);
            logger.info("消息发送到MQ成功: snowflakeId={}, userId={}, problemId={}, queueAhead={}",
                    snowflakeId, userId, req.getProblemId(), queueAhead);
        } catch (Exception e) {
            logger.error("发送提交记录消息到MQ失败： judgeInfo={}, error=", judgeInfo, e);
            // 可以在这里接入监控告警，让开发者知道MQ出了问题
        }
        JudgeResultVO vo = new JudgeResultVO();
        vo.setSnowflakeId(snowflakeId);
        vo.setStatus("等待评测");
        vo.setQueueAhead(queueAhead);
        vo.setDescription(buildWaitingDescription(queueAhead));
        return vo;
    }

    /** 根据队列前方等待数量生成等待评测的中文描述。 */
    private String buildWaitingDescription(Integer queueAhead) {
        if (queueAhead == null) {
            return JudgeStatusDescriber.describe("等待评测", "submit");
        }
        if (queueAhead <= 0) {
            return "等待评测：已加入评测队列，即将开始评测。";
        }
        return "等待评测：队列前方还有 " + queueAhead + " 位，请稍候…";
    }

    private Long parseLong(String value) {
        try {
            return value == null || value.isBlank() ? null : Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long parseOptionalLong(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(field + "参数不合法");
        }
    }

    private Long resolveTeamId(Long competitionId, Long userId, CompetitionVo competition) {
        if (competitionId == null || competitionId <= 0 || competition == null) {
            return null;
        }
        if (!"TEAM".equalsIgnoreCase(competition.getParticipantType())) {
            return null;
        }
        CompetitionTeam team = competitionTeamService.getTeamByMember(competitionId, userId);
        if (team != null) {
            return team.getId();
        }
        if (!isAdminOrSuperAdmin(userId)) {
            throw new BusinessException("团队赛需要管理员预先导入队伍后才能提交");
        }
        return null;
    }

    private boolean isAdminOrSuperAdmin(Long userId) {
        User user = userService.getUserEntityById(userId);
        if (user == null) {
            return false;
        }
        return RoleCode.ADMIN.equals(user.getIdentity()) || RoleCode.SUPER_ADMIN.equals(user.getIdentity());
    }

    @Override
    public JudgeResultVO testSubmission(TestCodeDTO req,Long userId) {
        boolean customTest = Boolean.TRUE.equals(req.getCustomTest());

        Long problemId = parseLong(req.getProblemId());
        Problem problem = problemService.getProblemLimits(problemId);
        if (problem == null) {
            throw new BusinessException("题目不存在或已被删除");
        }
        long timeLimit = problem.getTimeLimit() != null ? problem.getTimeLimit().longValue() : 1000L;
        long memoryLimit = problem.getMemoryLimit() != null ? problem.getMemoryLimit().longValue() : 256L;

        SampleRunRequest sampleReq = new SampleRunRequest();
        sampleReq.setLanguage(req.getOption());
        sampleReq.setCode(req.getCode());
        sampleReq.setInputExample(req.getInputExample());
        sampleReq.setOutputExample(customTest ? null : req.getOutputExample());
        sampleReq.setTimeLimit(timeLimit);
        sampleReq.setMemoryLimit(memoryLimit);
        RunResult result = judgeEngine.runSample(sampleReq);
        JudgeResultVO vo=new JudgeResultVO();
        if (customTest) {
            vo.setActualOutput(extractStdout(result));
        } else {
            vo.setStatus(result.getStatus());
            // 面向用户的中文描述，前端直接展示
            vo.setDescription(JudgeStatusDescriber.describe(result.getStatus(), "test"));
            // 结构化字段：失败用例的输入 / 期望输出 / 程序实际输出
            vo.setInput(result.getCaseInput());
            vo.setExpectedOutput(result.getCaseExpected());
            vo.setActualOutput(extractStdout(result));
            // errorInfo 仅承载非结构化诊断（编译错误日志、运行时 stderr 等）
            vo.setErrorInfo(extractStderr(result));
        }
        vo.setPassCount(result.getPassCount());
        vo.setTestCount(result.getTestCount());
        return vo;
    }

    private String extractStdout(RunResult result) {
        if (result == null || result.getFiles() == null || result.getFiles().getStdout() == null) {
            return "";
        }
        return result.getFiles().getStdout();
    }

    private String extractStderr(RunResult result) {
        if (result == null || result.getFiles() == null) {
            return null;
        }
        return result.getFiles().getStderr();
    }
}