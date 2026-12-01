package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.convert.SubmissionConvert;
import com.example.vnollxonlinejudge.model.base.PermissionCode;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.entity.CompetitionProblem;
import com.example.vnollxonlinejudge.model.entity.CompetitionTeam;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionTeamVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.submission.SubmissionVo;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.service.*;
import com.example.vnollxonlinejudge.utils.*;
import com.example.vnollxonlinejudge.websocket.CompetitionFirstBloodWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SubmissionServiceImpl extends ServiceImpl<SubmissionMapper,Submission> implements SubmissionService {
    private static final Logger logger = LoggerFactory.getLogger(SubmissionService.class);
    private final ProblemService problemService;
    private final RedisService redisService;
    private final UserService userService;
    private final CompetitionUserService competitionUserService;
    private final CompetitionService competitionService;
    private final CompetitionAccessService competitionAccessService;
    private final PermissionService permissionService;
    private final CompetitionTeamService competitionTeamService;
    private final SubmissionConvert submissionConvert;
    private final UserTagService userTagService;
    private final ProblemTagService problemTagService;
    private final CompetitionFirstBloodWebSocketHandler competitionFirstBloodWebSocketHandler;
    private final CompetitionProblemService competitionProblemService;
    private final UserSolvedProblemService userSolvedProblemService;

    @Autowired
    public SubmissionServiceImpl(
            @Lazy ProblemService problemService,
            @Lazy RedisService redisService,
            UserService userService,
            CompetitionUserService competitionUserService,
            @Lazy CompetitionService competitionService,
            CompetitionAccessService competitionAccessService,
            PermissionService permissionService,
            CompetitionTeamService competitionTeamService,
            UserTagService userTagService,
            ProblemTagService problemTagService,
            SubmissionConvert submissionConvert,
            CompetitionFirstBloodWebSocketHandler competitionFirstBloodWebSocketHandler,
            CompetitionProblemService competitionProblemService,
            UserSolvedProblemService userSolvedProblemService
    ) {
        this.problemService = problemService;
        this.redisService=redisService;
        this.userService=userService;
        this.competitionUserService=competitionUserService;
        this.competitionService=competitionService;
        this.competitionAccessService=competitionAccessService;
        this.permissionService=permissionService;
        this.competitionTeamService=competitionTeamService;
        this.userTagService=userTagService;
        this.problemTagService=problemTagService;
        this.submissionConvert=submissionConvert;
        this.competitionFirstBloodWebSocketHandler=competitionFirstBloodWebSocketHandler;
        this.competitionProblemService=competitionProblemService;
        this.userSolvedProblemService=userSolvedProblemService;
    }

    /** 一血去重标记的过期时间：比赛结束后仍保留一段时间，避免同一题重复广播。 */
    private static final long FIRST_BLOOD_TTL_SECONDS = 7L * 24 * 60 * 60;

    public SubmissionVo getSubmissionById(Long id, Long requesterUserId){
            Submission submission = this.getById(id);
            if (submission == null) {
                throw  new BusinessException("提交记录不存在");
            }
            Competition competition = null;
            if (isCompetitionSubmission(submission)) {
                competition = competitionAccessService.requireAccess(submission.getCompetitionId(), requesterUserId);
            }
            // IOI 实时按测试点计分，需要让选手在提交记录里看到通过点数
            boolean keepJudgeDetail = competition != null && "IOI".equalsIgnoreCase(competition.getRule());
            SubmissionVo vo = new SubmissionVo(submission, keepJudgeDetail);
            if (!canViewCode(submission, requesterUserId, hasViewAll(requesterUserId))) {
                vo.setCode(null);
            }
            return vo;
    }

    private boolean isCompetitionSubmission(Submission submission) {
        return submission.getCompetitionId() != null && submission.getCompetitionId() > 0;
    }

    private boolean hasViewAll(Long requesterUserId) {
        return requesterUserId != null
                && permissionService.hasPermission(requesterUserId, PermissionCode.SUBMISSION_VIEW_ALL);
    }

    private boolean canViewCode(Submission submission, Long requesterUserId, boolean viewAll) {
        if (!isCompetitionSubmission(submission)) {
            return true;
        }
        if (requesterUserId != null && requesterUserId.equals(submission.getUserId())) {
            return true;
        }
        return viewAll;
    }

    private void normalizeQuery(SubmissionQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(20);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        if (query.getCompetitionId() == null || query.getCompetitionId() < 0) {
            query.setCompetitionId(0L);
        }
        if (query.getUserId() != null && query.getUserId() < 0) {
            query.setUserId(0L);
        }
        if (query.getKeyword() != null) {
            String keyword = query.getKeyword().trim();
            query.setKeyword(keyword.length() > 100 ? keyword.substring(0, 100) : keyword);
        }
    }

    @Override
    public void addSubmission(Submission submission) {
        submission.setLanguage(normalizeLanguage(submission.getLanguage()));
        // 入库前给"等待评测"提交打上前方排队数快照：
        // 当前所有 status='等待评测' 的行数（不含本条，因为本条还没插入），
        // 即本条入队后将位于第 (count+1) 位，前方有 count 位。
        if ("等待评测".equals(submission.getStatus()) && submission.getQueueAhead() == null) {
            long ahead = this.count(new QueryWrapper<Submission>().eq("status", "等待评测"));
            submission.setQueueAhead((int) ahead);
        }
        this.save(submission);
    }

    @Override
    public String normalizeLanguage(String option) {
        if (option == null) {
            return "C++";
        }
        return switch (option) {
            case "java" -> "Java";
            case "python" -> "Python";
            default -> "C++";
        };
    }

    @Override
    public Submission findOiSubmission(Long competitionId, Long problemId, Long userId, Long teamId) {
        if (competitionId == null || problemId == null) {
            return null;
        }
        QueryWrapper<Submission> wrapper = new QueryWrapper<>();
        wrapper.eq("competition_id", competitionId)
                .eq("problem_id", problemId);
        if (teamId != null) {
            wrapper.eq("team_id", teamId);
        } else {
            wrapper.eq("user_id", userId);
        }
        wrapper.orderByDesc("snowflake_id").last("LIMIT 1");
        return this.getOne(wrapper);
    }

    @Override
    public void saveOiSubmission(Submission submission) {
        String dedupKey = buildOiDedupKey(submission);
        submission.setOiDedupKey(dedupKey);
        Submission existing = findOiSubmission(submission.getCompetitionId(), submission.getProblemId(),
                submission.getUserId(), submission.getTeamId());
        if (existing == null) {
            try {
                this.save(submission);
            } catch (DuplicateKeyException e) {
                // 并发保存：另一请求已先插入同一参赛者同一题的记录，退化为按去重键更新
                updateOiSubmissionByDedupKey(dedupKey, submission);
            }
        } else {
            submission.setId(existing.getId());
            submission.setSnowflakeId(existing.getSnowflakeId());
            LambdaUpdateWrapper<Submission> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(Submission::getId, existing.getId());
            applyOiSubmissionFields(wrapper, submission);
            this.update(wrapper);
        }
        // 保存落库后再处理结算标记：若这条“已保存”晚于结算收尾检查才写入，
        // 比赛会被翻回“未结算”，下一轮结算扫描会重新捡到它，避免永久漏评。
        competitionService.reopenSettlement(submission.getCompetitionId());
    }

    /** 去重键：同一比赛、题目、参赛者（个人=用户，团队=队伍）只允许一条 OI 保存记录。 */
    private String buildOiDedupKey(Submission submission) {
        if (submission.getCompetitionId() == null || submission.getProblemId() == null) {
            return null;
        }
        String participant;
        if (submission.getTeamId() != null) {
            participant = "T" + submission.getTeamId();
        } else if (submission.getUserId() != null) {
            participant = "U" + submission.getUserId();
        } else {
            return null;
        }
        return submission.getCompetitionId() + ":" + submission.getProblemId() + ":" + participant;
    }

    private void updateOiSubmissionByDedupKey(String dedupKey, Submission submission) {
        if (dedupKey == null) {
            return;
        }
        LambdaUpdateWrapper<Submission> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Submission::getOiDedupKey, dedupKey);
        applyOiSubmissionFields(wrapper, submission);
        this.update(wrapper);
    }

    private void applyOiSubmissionFields(LambdaUpdateWrapper<Submission> wrapper, Submission submission) {
        wrapper.set(Submission::getCode, submission.getCode())
                .set(Submission::getLanguage, submission.getLanguage())
                .set(Submission::getProblemName, submission.getProblemName())
                .set(Submission::getUserName, submission.getUserName())
                .set(Submission::getCreateTime, submission.getCreateTime())
                .set(Submission::getStatus, submission.getStatus())
                .set(Submission::getTime, 0L)
                .set(Submission::getMemory, 0L)
                .set(Submission::getErrorInfo, null)
                .set(Submission::getPassCount, null)
                .set(Submission::getTestCount, null)
                .set(Submission::getQueueAhead, null)
                .set(Submission::getOiDedupKey, submission.getOiDedupKey());
    }

    @Override
    public Submission getOiSubmissionForUser(Long competitionId, Long problemId, Long userId) {
        if (competitionId == null || problemId == null || userId == null) {
            return null;
        }
        Long teamId = null;
        CompetitionVo competition = competitionService.getCompetitionById(competitionId);
        if (competition != null && "TEAM".equalsIgnoreCase(competition.getParticipantType())) {
            CompetitionTeam team = competitionTeamService.getTeamByMember(competitionId, userId);
            teamId = team == null ? null : team.getId();
        }
        return findOiSubmission(competitionId, problemId, userId, teamId);
    }

    @Override
    public void processOiSubmission(JudgeInfo judgeInfo, String result) {
        if (!"答案正确".equals(result) || judgeInfo.getUserId() == null || judgeInfo.getProblemId() == null) {
            return;
        }
        Problem titleRow = problemService.getProblemTitleRow(judgeInfo.getProblemId());
        if (titleRow == null) {
            return;
        }
        Long competitionId = judgeInfo.getCompetitionId() == null ? 0L : judgeInfo.getCompetitionId();
        boolean firstSolve = userSolvedProblemService.insertSolveRecordIfAbsent(
                judgeInfo.getUserId(), judgeInfo.getProblemId(), competitionId, titleRow.getTitle());
        if (firstSolve) {
            updateTagPassStatusSafely(judgeInfo.getUserId(), judgeInfo.getProblemId(), 1L);
        }
    }

    @Override
    public void processSubmission(JudgeInfo judgeinfo, String result) {
        Long problemId = judgeinfo.getProblemId();
        Long userId = judgeinfo.getUserId();
        Long rawCompetitionId = judgeinfo.getCompetitionId();
        long competitionId = rawCompetitionId == null ? 0L : rawCompetitionId;
        Long snowflakeId = judgeinfo.getSnowflakeId();
        if (problemId == null || userId == null) {
            logger.warn("评测结果缺少 problemId/userId，跳过统计: snowflakeId={}", snowflakeId);
            return;
        }

        boolean rankCompetition = competitionId > 0;
        boolean teamCompetition = false;
        if (rankCompetition) {
            CompetitionVo competition;
            try {
                competition = competitionService.getCompetitionById(competitionId);
            } catch (Exception e) {
                logger.warn("比赛不存在或已删除，跳过比赛统计: competitionId={}, snowflakeId={}", competitionId, snowflakeId);
                return;
            }
            teamCompetition = "TEAM".equalsIgnoreCase(competition.getParticipantType());
            if (teamCompetition) {
                Long teamId = judgeinfo.getTeamId();
                if (teamId == null) {
                    // 管理员/超管在团队赛中没有队伍，仅作为测试提交，不计入排名与统计
                    logger.info("团队赛提交缺少 teamId，跳过排名统计: snowflakeId={}, userId={}, competitionId={}",
                            snowflakeId, userId, competitionId);
                    rankCompetition = false;
                } else if (competitionTeamService.getTeamVoById(teamId) == null) {
                    logger.warn("团队赛提交对应队伍不存在，跳过排名统计: snowflakeId={}, userId={}, competitionId={}, teamId={}",
                            snowflakeId, userId, competitionId, teamId);
                    rankCompetition = false;
                }
            }
        }

        // 比赛统计以服务端用户名为准，避免请求体伪造身份影响展示与落库
        String userName = null;
        if (rankCompetition) {
            User user = userService.getUserEntityById(userId);
            if (user != null && user.getName() != null) {
                userName = user.getName();
            }
            if (userName == null) {
                userName = "";
            }
            // 幂等创建参赛记录（INSERT IGNORE），保证结算时能更新到对应行
            competitionUserService.createRecord(competitionId, userId, userName);
        }

        Problem titleRow = problemService.getProblemTitleRow(problemId);
        if (titleRow == null) {
            logger.warn("题目不存在或已删除，跳过统计: problemId={}, snowflakeId={}", problemId, snowflakeId);
            return;
        }

        if ("答案正确".equals(result)) {
            // INSERT IGNORE 原子抢占首次通过：并发评测时只有一条能插入成功
            boolean firstSolve = userSolvedProblemService.insertSolveRecordIfAbsent(userId, problemId, competitionId, titleRow.getTitle());
            if (firstSolve) {
                updateTagPassStatusSafely(userId, titleRow.getId(), 1L);
            }
            if (!rankCompetition) {
                userService.updateSubmitCount(userId, firstSolve ? 1 : 0);
                problemService.updatePassCount(problemId, firstSolve ? 1 : 0);
            }
        } else {
            boolean alreadySolved = false;
            try {
                alreadySolved = problemService.isSolved(problemId, userId, competitionId);
            } catch (Exception e) {
                logger.warn("查询历史通过记录失败: userId={}, problemId={}, competitionId={}", userId, problemId, competitionId, e);
            }
            if (!alreadySolved) {
                // 未通过的提交只增加标签提交数，不能再增加通过数
                updateTagPassStatusSafely(userId, titleRow.getId(), 0L);
            }
            // 非比赛提交数无论此前是否 AC 都要累加，否则 AC 后的 WA/CE 会少算
            if (!rankCompetition) {
                userService.updateSubmitCount(userId, 0);
                problemService.updatePassCount(problemId, 0);
            }
        }
        // 一血在每次判题结束后按“提交顺序”重新判定：更早的提交可能还在评测中，
        // 不能简单地把“先判完的 AC”当作一血，否则公告与榜单 firstSolve 会不一致。
        if (rankCompetition) {
            tryAnnounceFirstBlood(competitionId, problemId, titleRow, teamCompetition);
        }
    }

    /**
     * 标签统计属于旁路数据，表上有 (userId, tag) 唯一键，并发提交可能冲突；
     * 失败只记日志，不能影响比赛统计（solve 记录 / 一血已完成）。
     */
    private void updateTagPassStatusSafely(Long userId, Long problemId, long isPass) {
        try {
            List<String> tagList = problemTagService.getTagNames(problemId);
            userTagService.updateTagPassStatus(userId, tagList, isPass);
        } catch (Exception e) {
            logger.error("更新用户标签统计失败: userId={}, problemId={}", userId, problemId, e);
        }
    }

    /**
     * 一血广播：归属按“提交时间最早且 AC”判定，与榜单 firstSolve 口径一致，
     * 而不是按评测完成先后——并发评测下先判完的不一定是先提交的。
     *
     * <p>若仍有提交更早但尚未判完的记录，一血尚未确定，先不广播；
     * 等它们全部判完后，由之后任意一条判题结果再次触发本方法。Redis SETNX 只负责
     * 多线程/多实例下只广播一次，广播内容始终取自数据库认定的最早 AC。</p>
     */
    private void tryAnnounceFirstBlood(long competitionId, Long problemId, Problem titleRow, boolean teamCompetition) {
        String key = "competition_first_blood:" + competitionId + ":" + problemId;
        if (redisService.IsExists(key)) {
            return;
        }
        QueryWrapper<Submission> winnerWrapper = new QueryWrapper<>();
        winnerWrapper.select("id", "snowflake_id", "user_id", "team_id", "user_name", "create_time")
                .eq("competition_id", competitionId)
                .eq("problem_id", problemId)
                .eq("status", "答案正确");
        if (teamCompetition) {
            // 与榜单一致：管理员无队伍的测试提交不参与一血
            winnerWrapper.isNotNull("team_id");
        } else {
            winnerWrapper.isNotNull("user_id");
        }
        winnerWrapper.orderByAsc("create_time").orderByAsc("snowflake_id").orderByAsc("id")
                .last("LIMIT 1");
        Submission winner = this.getOne(winnerWrapper);
        if (winner == null || winner.getSnowflakeId() == null || winner.getCreateTime() == null) {
            return;
        }
        // 还有更早提交仍在等待/评测中：它们仍可能成为一血，暂缓广播
        QueryWrapper<Submission> earlierPending = new QueryWrapper<>();
        earlierPending.eq("competition_id", competitionId)
                .eq("problem_id", problemId)
                .in("status", "等待评测", "评测中")
                .and(w -> w.lt("create_time", winner.getCreateTime())
                        .or(x -> x.eq("create_time", winner.getCreateTime())
                                .lt("snowflake_id", winner.getSnowflakeId())));
        if (this.count(earlierPending) > 0) {
            return;
        }
        if (!redisService.setIfAbsent(key, String.valueOf(winner.getSnowflakeId()), FIRST_BLOOD_TTL_SECONDS)) {
            return;
        }
        competitionFirstBloodWebSocketHandler.sendFirstBlood(
                competitionId, problemId,
                getCompetitionProblemLabel(competitionId, problemId),
                titleRow.getTitle(),
                resolveParticipantDisplayName(winner, teamCompetition));
    }

    /** 展示名以服务端数据为准；队伍或用户已删除时回退到提交时记录的名字。 */
    private String resolveParticipantDisplayName(Submission winner, boolean teamCompetition) {
        String displayName = null;
        if (teamCompetition && winner.getTeamId() != null) {
            CompetitionTeamVo teamVo = competitionTeamService.getTeamVoById(winner.getTeamId());
            displayName = teamVo == null ? null : teamVo.getTeamName();
        } else if (winner.getUserId() != null) {
            User user = userService.getUserEntityById(winner.getUserId());
            displayName = user == null ? null : user.getName();
        }
        if (displayName == null || displayName.isBlank()) {
            displayName = winner.getUserName();
        }
        return displayName == null || displayName.isBlank() ? "某位选手" : displayName;
    }

    private String getCompetitionProblemLabel(Long competitionId, Long problemId) {
        List<CompetitionProblem> problems = competitionProblemService.getProblemList(competitionId);
        for (int i = 0; i < problems.size(); i++) {
            if (Objects.equals(problems.get(i).getProblemId(), problemId)) {
                return String.valueOf((char) ('A' + i));
            }
        }
        return "";
    }
    @Override
    public void deleteSubmissionsByProblemId(Long problemId) {
        QueryWrapper<Submission>wrapper=new QueryWrapper<>();
        wrapper.eq("problem_id",problemId);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public List<SubmissionVo> getSubmissionList(SubmissionQuery submissionQuery, Long requesterUserId) {
        normalizeQuery(submissionQuery);
        Long competitionId = submissionQuery.getCompetitionId();
        Competition competition = null;
        if (competitionId != null && competitionId > 0) {
            competition = competitionAccessService.requireAccess(competitionId, requesterUserId);
        } else if (requesterUserId == null) {
            throw new BusinessException("请先登录");
        }
        // IOI 实时按测试点计分，需要让选手在提交记录里看到通过点数
        boolean keepJudgeDetail = competition != null && "IOI".equalsIgnoreCase(competition.getRule());

        QueryWrapper<Submission> wrapper = buildQueryWrapper(submissionQuery);
        wrapper.orderByDesc("snowflake_id").orderByDesc("id");
        Page<Submission> page = new Page<>(submissionQuery.getPageNum(), submissionQuery.getPageSize());
        Page<Submission> result = this.page(page, wrapper);

        List<Submission> records = result.getRecords();
        List<SubmissionVo> submissionVos = keepJudgeDetail
                ? submissionConvert.toVoListKeepingJudgeDetail(records)
                : submissionConvert.toVoList(records);
        if (competitionId != null && competitionId > 0) {
            boolean teamCompetition = competition != null && "TEAM".equalsIgnoreCase(competition.getParticipantType());
            if (teamCompetition) {
                Set<Long> teamIds = records.stream()
                        .map(Submission::getTeamId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                Map<Long, String> teamNames = competitionTeamService.getTeamNamesByIds(teamIds);
                for (int i = 0; i < records.size(); i++) {
                    Long teamId = records.get(i).getTeamId();
                    if (teamId == null) continue;
                    String teamName = teamNames.get(teamId);
                    if (teamName != null) {
                        submissionVos.get(i).setUserName(teamName);
                    }
                }
            }
        }

        boolean viewAll = hasViewAll(requesterUserId);
        for (int i = 0; i < records.size(); i++) {
            if (!canViewCode(records.get(i), requesterUserId, viewAll)) {
                submissionVos.get(i).setCode(null);
            }
        }
        fillQueueAhead(records, submissionVos);
        return submissionVos;

    }

    /**
     * 列表查询时懒计算"等待评测"提交在队列中前方还有多少位，覆盖入库时落库的快照值。
     * snowflakeId 单调递增 + 队列同优先级 FIFO ⇒
     * 前方人数 = 当前所有 status='等待评测' 中 snowflakeId 比自己小的数量。
     * 仅当当前页存在等待评测的提交时才发起一次轻量查询拉全部 waiting 的 snowflakeId。
     */
    private void fillQueueAhead(List<Submission> records, List<SubmissionVo> vos) {
        if (records == null || records.isEmpty()) return;
        // 先把非"等待评测"行的 queueAhead 置空，避免 DB 中残留的入库快照误导前端
        for (SubmissionVo vo : vos) {
            if (!"等待评测".equals(vo.getStatus())) {
                vo.setQueueAhead(null);
            }
        }
        boolean hasWaiting = false;
        for (SubmissionVo vo : vos) {
            if ("等待评测".equals(vo.getStatus())) { hasWaiting = true; break; }
        }
        if (!hasWaiting) return;
        QueryWrapper<Submission> w = new QueryWrapper<>();
        w.select("snowflake_id").eq("status", "等待评测").orderByAsc("snowflake_id");
        List<Long> waitingIds = this.baseMapper.selectList(w).stream()
                .map(Submission::getSnowflakeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        for (int i = 0; i < records.size(); i++) {
            Submission s = records.get(i);
            SubmissionVo vo = vos.get(i);
            if (!"等待评测".equals(vo.getStatus()) || s.getSnowflakeId() == null) continue;
            int idx = Collections.binarySearch(waitingIds, s.getSnowflakeId());
            // 找到则前方数量等于 idx；未找到（极小概率竞态：已被消费者拉走改为评测中）则取插入点
            int ahead = idx >= 0 ? idx : -idx - 1;
            vo.setQueueAhead(Math.max(0, ahead));
        }
    }

    @Override
    public Long getCount(SubmissionQuery submissionQuery, Long requesterUserId) {
        normalizeQuery(submissionQuery);
        if (submissionQuery.getCompetitionId() != null && submissionQuery.getCompetitionId() > 0) {
            competitionAccessService.requireAccess(submissionQuery.getCompetitionId(), requesterUserId);
        }
        QueryWrapper<Submission> wrapper = buildQueryWrapper(submissionQuery);
        return this.count(wrapper);
    }

    @Override
    public void deleteSubmissionsByCompetitionId(Long competitionId) {
        QueryWrapper<Submission> wrapper=new QueryWrapper<>();
        wrapper.eq("competition_id",competitionId);
        this.baseMapper.delete(wrapper);
    }

    @Override
    public boolean updateSubmissionJudgeStatusBySnowflake(Long snowflakeId, String judgeStatus, Long time, Long memory, String errorInfo, Integer passCount, Integer testCount) {
        if (snowflakeId == null) {
            return false;
        }
        LambdaUpdateWrapper<Submission> wrapper = new LambdaUpdateWrapper<>();
        // 只允许覆盖仍在等待/评测中的记录：如果判题期间用户重新保存了代码（OI 边界场景），
        // 状态已变回“已保存”，旧代码的评测结果必须丢弃，不能覆盖新代码。
        wrapper.eq(Submission::getSnowflakeId, snowflakeId)
                .in(Submission::getStatus, "等待评测", "评测中")
                .set(Submission::getStatus, judgeStatus)
                .set(time != null, Submission::getTime, time)
                .set(memory != null, Submission::getMemory, memory)
                .set(errorInfo != null, Submission::getErrorInfo, errorInfo)
                .set(passCount != null, Submission::getPassCount, passCount)
                .set(testCount != null, Submission::getTestCount, testCount);
        return this.update(wrapper);
    }

    @Override
    public boolean tryMarkJudging(Long snowflakeId, boolean allowJudgingStatus) {
        if (snowflakeId == null) {
            return false;
        }
        List<String> allowedStatuses = allowJudgingStatus
                ? List.of("等待评测", "评测中")
                : List.of("等待评测");
        LambdaUpdateWrapper<Submission> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Submission::getSnowflakeId, snowflakeId)
                .in(Submission::getStatus, allowedStatuses)
                .set(Submission::getStatus, "评测中");
        return this.update(wrapper);
    }

    @Override
    public boolean markJudgeErrorIfPending(Long snowflakeId, String errorInfo) {
        if (snowflakeId == null) {
            return false;
        }
        LambdaUpdateWrapper<Submission> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(Submission::getSnowflakeId, snowflakeId)
                .in(Submission::getStatus, List.of("等待评测", "评测中"))
                .set(Submission::getStatus, "判题错误");
        if (errorInfo != null) {
            wrapper.set(Submission::getErrorInfo, errorInfo);
        }
        return this.update(wrapper);
    }

    @Override
    public Map<Long, CompetitionProblemStatVo> getProblemStats(Long competitionId, boolean team) {
        Map<Long, CompetitionProblemStatVo> result = new HashMap<>();
        if (competitionId == null) {
            return result;
        }
        List<CompetitionProblemStatVo> stats = team
                ? this.baseMapper.countProblemStatsByTeam(competitionId)
                : this.baseMapper.countProblemStatsByUser(competitionId);
        if (stats != null) {
            for (CompetitionProblemStatVo stat : stats) {
                if (stat.getProblemId() != null) {
                    result.put(stat.getProblemId(), stat);
                }
            }
        }
        return result;
    }


    private QueryWrapper<Submission> buildQueryWrapper(SubmissionQuery query) {
        QueryWrapper<Submission> wrapper = new QueryWrapper<>();

        wrapper.eq("competition_id", query.getCompetitionId() == null ? 0L : query.getCompetitionId());
        if (query.getUserId() != null && query.getUserId() != 0) {
            wrapper.eq("user_id", query.getUserId());
        }
        if (StringUtils.isNotBlank(query.getLanguage())) {
            wrapper.eq("language", query.getLanguage());
        }
        if (StringUtils.isNotBlank(query.getStatus())) {
            wrapper.eq("status", query.getStatus());
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> {
                if (keyword.matches("^-?\\d+$")) {
                    w.eq("problem_id", Long.parseLong(keyword)).or();
                }
                w.like("user_name", keyword)
                        .or()
                        .like("problem_name", keyword);
            });
        }
        return wrapper;
    }
}
