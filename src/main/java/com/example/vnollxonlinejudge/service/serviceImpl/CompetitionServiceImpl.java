package com.example.vnollxonlinejudge.service.serviceImpl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.vnollxonlinejudge.model.entity.*;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemBriefVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionProblemStatVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionRanklistVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionTeamVo;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.user.UserVo;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.*;
import com.example.vnollxonlinejudge.model.base.RoleCode;
import com.example.vnollxonlinejudge.service.*;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CompetitionServiceImpl extends ServiceImpl<CompetitionMapper, Competition> implements CompetitionService {
    private static final Logger logger = LoggerFactory.getLogger(CompetitionService.class);

    private static final String STATUS_ACCEPTED = "答案正确";
    private static final String STATUS_SAVED = "已保存";
    private static final String STATUS_PENDING = "等待评测";
    private static final String STATUS_JUDGING = "评测中";
    private static final String STATUS_JUDGE_ERROR = "判题错误";
    private static final int SETTLE_BATCH_SIZE = 500;
    /** OI 每题按通过测试点比例折算为百分制。 */
    private static final int OI_PROBLEM_MAX_SCORE = 100;
    /** 榜单短 TTL 缓存：只用于抗并发读，MySQL 仍是唯一事实来源，缓存丢失会自动回源重算。 */
    private static final String RANKLIST_CACHE_KEY = "competition:ranklist:%d";
    private static final long RANKLIST_CACHE_TTL_SECONDS = 5L;

    private final CompetitionUserService competitionUserService;
    private final CompetitionProblemService competitionProblemService;
    private final UserSolvedProblemService userSolvedProblemService;
    private final SubmissionService submissionService;
    private final SubmissionMapper submissionMapper;
    private final ProblemMapper problemMapper;
    private final CompetitionTeamMapper competitionTeamMapper;
    private final CompetitionTeamMemberMapper competitionTeamMemberMapper;
    private final CompetitionTeamService competitionTeamService;
    private final UserService userService;
    private final RedisService redisService;
    private final ObjectMapper objectMapper;

    @Autowired
    public CompetitionServiceImpl(
            @Lazy CompetitionUserService competitionUserService,
            CompetitionProblemService competitionProblemService,
            UserSolvedProblemService userSolvedProblemService,
            SubmissionService submissionService,
            SubmissionMapper submissionMapper,
            ProblemMapper problemMapper,
            CompetitionTeamMapper competitionTeamMapper,
            CompetitionTeamMemberMapper competitionTeamMemberMapper,
            @Lazy CompetitionTeamService competitionTeamService,
            UserService userService,
            RedisService redisService,
            ObjectMapper objectMapper
    ) {
        this.competitionUserService=competitionUserService;
        this.competitionProblemService=competitionProblemService;
        this.userSolvedProblemService=userSolvedProblemService;
        this.submissionService=submissionService;
        this.submissionMapper=submissionMapper;
        this.problemMapper=problemMapper;
        this.competitionTeamMapper=competitionTeamMapper;
        this.competitionTeamMemberMapper=competitionTeamMemberMapper;
        this.competitionTeamService=competitionTeamService;
        this.userService=userService;
        this.redisService=redisService;
        this.objectMapper=objectMapper;
    }

    @Override
    public CompetitionVo getCompetitionById(Long id) {
        Competition competition = this.baseMapper.selectById(id);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        return new CompetitionVo(competition);
    }

    @Override
    public CompetitionVo createCompetition(String title, String description, String beginTime, String endTime, String password, Boolean needPassword, String participantType, String rule) {
        boolean need = Boolean.TRUE.equals(needPassword);
        if (need && (password == null || password.isBlank())) {
            throw new BusinessException("开启密码保护时必须设置比赛密码");
        }
        Competition competition = new Competition();
        competition.setTitle(title);
        competition.setDescription(description);
        competition.setBeginTime(beginTime);
        competition.setEndTime(endTime);
        competition.setPassword(need ? password : null);
        competition.setNeedPassword(need);
        competition.setParticipantType(normalizeParticipantType(participantType));
        competition.setRule(normalizeRule(rule));
        competition.setIsSettled(false);

        this.save(competition);
        return new CompetitionVo(competition);
    }

    @Override
    public CompetitionVo updateCompetition(Long id, String title, String description, String beginTime, String endTime, String password, Boolean needPassword, String participantType, String rule) {
        Competition competition=this.getById(id);
        if (competition==null){
            throw new BusinessException("比赛不存在或已被删除");
        }
        enforceTimeFrozenAfterEnd(competition, beginTime, endTime);
        boolean need = Boolean.TRUE.equals(needPassword);
        if (need) {
            if (password != null && !password.isBlank()) {
                competition.setPassword(password);
            } else if (competition.getPassword() == null || competition.getPassword().isBlank()) {
                throw new BusinessException("开启密码保护时必须设置比赛密码");
            }
            // 留空表示保持原密码不变
        } else {
            competition.setPassword(null);
        }
        competition.setTitle(title);
        competition.setDescription(description);
        competition.setBeginTime(beginTime);
        competition.setEndTime(endTime);
        competition.setNeedPassword(need);
        competition.setParticipantType(normalizeParticipantType(participantType));
        String normalizedRule = normalizeRule(rule);
        String oldRule = normalizeRule(competition.getRule());
        if (!normalizedRule.equals(oldRule)
                && submissionMapper.selectCount(new QueryWrapper<Submission>()
                        .eq("competition_id", id)) > 0) {
            throw new BusinessException("比赛已有提交，不能修改赛制");
        }
        competition.setRule(normalizedRule);
        // OI 比赛编辑后重新交给结算任务检查，避免延长结束时间后新保存的代码不再被投递
        if (!normalizedRule.equals(oldRule) || "OI".equals(normalizedRule)) {
            competition.setIsSettled(false);
        }
        this.updateById(competition);
        invalidateRanklistCache(id);
        return new CompetitionVo(competition);
    }

    /**
     * 比赛结束后冻结比赛时间：结算（尤其 OI 赛后统一评测）以 end_time 为时间边界，
     * 结束后再改时间会让“已结算/已评测”的记录与新时间窗口错位。
     * 管理员表单会把原时间原样带回，所以只在时间真的发生变化时拒绝，不影响改标题等其他信息。
     */
    private void enforceTimeFrozenAfterEnd(Competition competition, String beginTime, String endTime) {
        LocalDateTime end = DateTimeUtils.parseOrNull(competition.getEndTime());
        if (end == null || LocalDateTime.now(DateTimeUtils.BEIJING_ZONE).isBefore(end)) {
            return;
        }
        boolean timeChanged = !Objects.equals(beginTime, competition.getBeginTime())
                || !Objects.equals(endTime, competition.getEndTime());
        if (timeChanged) {
            throw new BusinessException("比赛已结束，不能再修改比赛时间");
        }
    }

    private String normalizeParticipantType(String participantType) {
        return "TEAM".equalsIgnoreCase(participantType) ? "TEAM" : "INDIVIDUAL";
    }

    private String normalizeRule(String rule) {
        if ("OI".equalsIgnoreCase(rule)) {
            return "OI";
        }
        if ("IOI".equalsIgnoreCase(rule)) {
            return "IOI";
        }
        return "ACM";
    }

    @Override
    public List<CompetitionVo> getCompetitionList(int pageNum, int pageSize, String keyword) {
        QueryWrapper<Competition> wrapper=new QueryWrapper<>();
        List<Competition> competitionList;
        if (StringUtils.isNotBlank(keyword)){
            wrapper.like("title",keyword);
            Page<Competition> page = new Page<>(pageNum, pageSize);
            competitionList=this.page(page, wrapper).getRecords();
        }
        else if (pageNum == 0) {
            competitionList = this.list(wrapper);
        } else {
            Page<Competition> page = new Page<>(pageNum, pageSize);
            competitionList = this.page(page, wrapper).getRecords();
        }
        return competitionList.stream()
                .map(CompetitionVo::new)
                .collect(Collectors.toList());
    }

    @Override
    public Long getCount(String keyword) {
        QueryWrapper<Competition>wrapper=new QueryWrapper<>();
        if (StringUtils.isNotBlank(keyword)) {
            wrapper.like("title", keyword);
        }
        return this.count(wrapper);
    }

    @Override
    public List<CompetitionProblemBriefVo> getProblemList(Long competitionId, Long userId) {
        validateCompetitionParticipation(competitionId, userId);
        Competition competition = this.baseMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        boolean teamCompetition = "TEAM".equalsIgnoreCase(competition.getParticipantType());
        Set<Long> solvedIds = userSolvedProblemService.getSolvedProblemIdsInCompetition(userId, competitionId);
        // OI：一次性查出当前用户/队伍已保存的题目，供题单列表展示“已保存”
        Set<Long> savedProblemIds = new HashSet<>();
        if ("OI".equalsIgnoreCase(competition.getRule())) {
            Long teamId = null;
            if (teamCompetition) {
                CompetitionTeam team = competitionTeamService.getTeamByMember(competitionId, userId);
                teamId = team == null ? null : team.getId();
            }
            QueryWrapper<Submission> savedWrapper = new QueryWrapper<>();
            savedWrapper.eq("competition_id", competitionId)
                    .eq("status", STATUS_SAVED)
                    .select("problem_id");
            if (teamCompetition) {
                if (teamId == null) {
                    savedWrapper.apply("1 = 0");
                } else {
                    savedWrapper.eq("team_id", teamId);
                }
            } else {
                savedWrapper.eq("user_id", userId);
            }
            for (Submission submission : submissionMapper.selectList(savedWrapper)) {
                if (submission.getProblemId() != null) {
                    savedProblemIds.add(submission.getProblemId());
                }
            }
        }
        List<CompetitionProblem> ordered = competitionProblemService.getProblemList(competitionId);
        Map<Long, Problem> titleMap = loadTitles(
                ordered.stream().map(CompetitionProblem::getProblemId).collect(Collectors.toList()));
        Map<Long, CompetitionProblemStatVo> statMap = submissionService.getProblemStats(competitionId, teamCompetition);

        List<CompetitionProblemBriefVo> problems = new ArrayList<>();
        for (CompetitionProblem competitionProblem : ordered) {
            Problem titleRow = titleMap.get(competitionProblem.getProblemId());
            if (titleRow == null) {
                throw new BusinessException("题目不存在或已被删除");
            }
            CompetitionProblemBriefVo vo = new CompetitionProblemBriefVo();
            vo.setId(titleRow.getId());
            vo.setTitle(titleRow.getTitle());
            CompetitionProblemStatVo stat = statMap.get(titleRow.getId());
            vo.setPassCount(stat == null || stat.getPassCount() == null ? 0 : stat.getPassCount());
            vo.setSubmitCount(stat == null || stat.getSubmitCount() == null ? 0 : stat.getSubmitCount());
            vo.setIsSolved(solvedIds.contains(vo.getId()));
            vo.setIsSaved(savedProblemIds.contains(vo.getId()));
            problems.add(vo);
        }
        return problems;
    }

    @Override
    public void checkParticipation(Long competitionId, Long userId) {
        validateCompetitionParticipation(competitionId, userId);
    }

    private void validateCompetitionParticipation(Long competitionId, Long userId) {
        Competition competition = this.baseMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        if (!"TEAM".equalsIgnoreCase(competition.getParticipantType())) {
            return;
        }
        if (isAdminOrSuperAdmin(userId)) {
            return;
        }
        if (competitionTeamService.getTeamByMember(competitionId, userId) == null) {
            throw new BusinessException("无权参加该比赛");
        }
    }

    private boolean isAdminOrSuperAdmin(Long userId) {
        User user = userService.getUserEntityById(userId);
        if (user == null) {
            return false;
        }
        return RoleCode.ADMIN.equals(user.getIdentity()) || RoleCode.SUPER_ADMIN.equals(user.getIdentity());
    }

    /** 批量加载题目标题，避免逐题查询（N+1）。 */
    private Map<Long, Problem> loadTitles(Collection<Long> problemIds) {
        if (problemIds == null || problemIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper<Problem> wrapper = new QueryWrapper<>();
        wrapper.select("id", "title").in("id", problemIds);
        return problemMapper.selectList(wrapper).stream()
                .collect(Collectors.toMap(Problem::getId, p -> p, (a, b) -> a));
    }

    /** 按比赛配置的题目顺序构建表头（只含 id/title/label）。 */
    private List<CompetitionRanklistVo.ProblemRankVo> loadProblemRanks(Long competitionId) {
        List<CompetitionProblem> ordered = competitionProblemService.getProblemList(competitionId);
        Map<Long, Problem> titleMap = loadTitles(
                ordered.stream().map(CompetitionProblem::getProblemId).collect(Collectors.toList()));
        List<CompetitionRanklistVo.ProblemRankVo> ranks = new ArrayList<>();
        for (CompetitionProblem competitionProblem : ordered) {
            Problem titleRow = titleMap.get(competitionProblem.getProblemId());
            if (titleRow == null) {
                continue;
            }
            CompetitionRanklistVo.ProblemRankVo rankVo = new CompetitionRanklistVo.ProblemRankVo();
            rankVo.setId(titleRow.getId());
            rankVo.setTitle(titleRow.getTitle());
            rankVo.setLabel(String.valueOf((char) ('A' + ranks.size())));
            ranks.add(rankVo);
        }
        return ranks;
    }

    @Override
    public List<UserVo> getUserList(Long competitionId) {
        List<UserVo> result = new ArrayList<>();
        for (CompetitionUser competitionUser : competitionUserService.getUserList(competitionId)) {
            UserVo vo = new UserVo();
            vo.setId(competitionUser.getUserId());
            vo.setName(competitionUser.getName());
            vo.setPassCount(competitionUser.getPassCount());
            vo.setPenaltyTime(competitionUser.getPenaltyTime());
            result.add(vo);
        }
        return result;
    }

    /**
     * 榜单读接口：先读 Redis 短 TTL 缓存。榜单从 submission 表实时派生，缓存只用于
     * 把“每个观众每 10 秒一次全量重算”合并为“每 5 秒最多一次”，Redis 不可用时自动回源。
     */
    @Override
    public CompetitionRanklistVo getRanklist(Long competitionId) {
        String cacheKey = ranklistCacheKey(competitionId);
        String cached = redisService.getValueByKey(cacheKey);
        if (cached != null && !cached.isBlank()) {
            try {
                return objectMapper.readValue(cached, CompetitionRanklistVo.class);
            } catch (Exception e) {
                logger.warn("读取榜单缓存失败，回源数据库: competitionId={}", competitionId, e);
            }
        }
        CompetitionRanklistVo ranklist = buildRanklist(competitionId);
        try {
            redisService.setKeyOverwrite(cacheKey, objectMapper.writeValueAsString(ranklist),
                    RANKLIST_CACHE_TTL_SECONDS);
        } catch (Exception e) {
            logger.warn("写入榜单缓存失败: competitionId={}", competitionId, e);
        }
        return ranklist;
    }

    private String ranklistCacheKey(Long competitionId) {
        return String.format(RANKLIST_CACHE_KEY, competitionId);
    }

    private void invalidateRanklistCache(Long competitionId) {
        if (competitionId != null && competitionId > 0) {
            redisService.deleteKey(ranklistCacheKey(competitionId));
        }
    }

    /** 结算任务需要最新数据，绕过缓存直接重算。 */
    private CompetitionRanklistVo buildRanklist(Long competitionId) {
        Competition competition = this.baseMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        boolean teamCompetition = "TEAM".equalsIgnoreCase(competition.getParticipantType());
        boolean oiCompetition = "OI".equalsIgnoreCase(competition.getRule());
        boolean ioiCompetition = "IOI".equalsIgnoreCase(competition.getRule());
        boolean scoredCompetition = oiCompetition || ioiCompetition;

        List<CompetitionRanklistVo.ProblemRankVo> problemRanks = loadProblemRanks(competitionId);
        Map<Long, Integer> problemOrderMap = new HashMap<>();
        for (int i = 0; i < problemRanks.size(); i++) {
            problemOrderMap.put(problemRanks.get(i).getId(), i);
        }

        // 榜单/题目统计全部从 submission 表派生；只取需要展示的列，避免加载代码和错误详情。
        // 未判完的提交在后续所有统计里都会被跳过，直接在 SQL 层过滤，减少传输和内存占用
        // （OI 未结算时全部是“已保存”，这里会直接查到空集）。
        QueryWrapper<Submission> submissionWrapper = new QueryWrapper<>();
        submissionWrapper.eq("competition_id", competitionId)
                .notIn("status", STATUS_SAVED, STATUS_PENDING, STATUS_JUDGING, STATUS_JUDGE_ERROR)
                .select("id", "competition_id", "problem_id", "user_id", "team_id", "user_name", "status",
                        "create_time", "snowflake_id", "pass_count", "test_count")
                .orderByAsc("create_time").orderByAsc("snowflake_id").orderByAsc("id");
        List<Submission> submissions = submissionMapper.selectList(submissionWrapper);

        // 每题统计：提交数 + 通过人数/队伍数
        Map<Long, Integer> submitCounts = new HashMap<>();
        Map<Long, Set<Object>> passParticipants = new HashMap<>();
        for (Submission submission : submissions) {
            Long problemId = submission.getProblemId();
            if (problemId == null || !problemOrderMap.containsKey(problemId) || !isJudgedStatus(submission.getStatus())) {
                continue;
            }
            if (teamCompetition && submission.getTeamId() == null) {
                continue;
            }
            if (!teamCompetition && submission.getUserId() == null) {
                continue;
            }
            submitCounts.merge(problemId, 1, Integer::sum);
            if (STATUS_ACCEPTED.equals(submission.getStatus())
                    || (scoredCompetition && isFullOiScore(submission))) {
                Object participant = teamCompetition ? submission.getTeamId() : submission.getUserId();
                passParticipants.computeIfAbsent(problemId, k -> new HashSet<>()).add(participant);
            }
        }
        for (CompetitionRanklistVo.ProblemRankVo problemRank : problemRanks) {
            problemRank.setSubmitCount(submitCounts.getOrDefault(problemRank.getId(), 0));
            Set<Object> participants = passParticipants.get(problemRank.getId());
            problemRank.setPassCount(participants == null ? 0 : participants.size());
        }

        Map<String, CompetitionRanklistVo.UserRankVo> userMap = new LinkedHashMap<>();
        if (teamCompetition) {
            QueryWrapper<CompetitionTeam> teamWrapper = new QueryWrapper<>();
            teamWrapper.eq("competition_id", competitionId).orderByAsc("id");
            List<CompetitionTeam> teams = competitionTeamMapper.selectList(teamWrapper);
            if (teams == null) {
                teams = List.of();
            }
            Map<Long, List<CompetitionTeamMember>> membersByTeam = new HashMap<>();
            if (teams != null && !teams.isEmpty()) {
                List<Long> teamIds = teams.stream().map(CompetitionTeam::getId).toList();
                QueryWrapper<CompetitionTeamMember> memberWrapper = new QueryWrapper<>();
                memberWrapper.in("team_id", teamIds).orderByAsc("id");
                membersByTeam = competitionTeamMemberMapper.selectList(memberWrapper).stream()
                        .collect(Collectors.groupingBy(CompetitionTeamMember::getTeamId));
            }
            for (CompetitionTeam team : teams) {
                CompetitionRanklistVo.UserRankVo userRankVo = createEmptyRankUser(team.getId(), team.getTeamName(), problemRanks);
                userRankVo.setType("TEAM");
                String rankKey = getTeamRankKey(team.getId());
                for (CompetitionTeamMember member : membersByTeam.getOrDefault(team.getId(), List.of())) {
                    CompetitionTeamVo.MemberVo memberVo = new CompetitionTeamVo.MemberVo();
                    memberVo.setRealName(member.getRealName());
                    userRankVo.getMembers().add(memberVo);
                }
                userMap.put(rankKey, userRankVo);
            }
        } else {
            for (UserVo user : getUserList(competitionId)) {
                CompetitionRanklistVo.UserRankVo userRankVo = createEmptyRankUser(user.getId(), user.getName(), problemRanks);
                userRankVo.setPassCount(user.getPassCount() == null ? 0 : user.getPassCount());
                userRankVo.setPenaltyTime(user.getPenaltyTime() == null ? 0 : user.getPenaltyTime());
                userMap.put(userRankKey(user.getId()), userRankVo);
            }
            // 为不在 competition_user 中的提交者批量补权威用户名（按 userId 聚合，避免 uname 伪造污染他人行）
            Set<Long> missingUids = new HashSet<>();
            for (Submission submission : submissions) {
                if (submission.getUserId() != null
                        && isJudgedStatus(submission.getStatus())
                        && !userMap.containsKey(userRankKey(submission.getUserId()))) {
                    missingUids.add(submission.getUserId());
                }
            }
            if (!missingUids.isEmpty()) {
                for (User user : userService.getUsersByIds(missingUids)) {
                    if (user != null && user.getId() != null) {
                        userMap.putIfAbsent(userRankKey(user.getId()),
                                createEmptyRankUser(user.getId(), user.getName(), problemRanks));
                    }
                }
            }
        }

        // IOI：记录每个参赛者“当前总分最后一次提升”的时间，用于同分排序
        Map<String, String> lastImproveTimeMap = new HashMap<>();
        Map<Long, String> firstAcceptedMap = new HashMap<>();
        for (Submission submission : submissions) {
            Long problemId = submission.getProblemId();
            if (problemId == null || !problemOrderMap.containsKey(problemId) || !isJudgedStatus(submission.getStatus())) {
                continue;
            }
            if (!teamCompetition && submission.getUserId() == null) {
                continue;
            }
            String rankKey;
            if (teamCompetition) {
                // 团队赛：按 submission.team_id 直接定位团队行；无 team_id（管理员测试提交）则跳过
                if (submission.getTeamId() == null) {
                    continue;
                }
                rankKey = getTeamRankKey(submission.getTeamId());
            } else {
                rankKey = userRankKey(submission.getUserId());
            }
            CompetitionRanklistVo.UserRankVo userRankVo = userMap.get(rankKey);
            if (userRankVo == null) {
                if (teamCompetition) {
                    continue;
                }
                userRankVo = createEmptyRankUser(submission.getUserId(), submission.getUserName(), problemRanks);
                userMap.put(rankKey, userRankVo);
            }
            if (!teamCompetition && userRankVo.getId() == null && submission.getUserId() != null) {
                userRankVo.setId(submission.getUserId());
            }

            CompetitionRanklistVo.ProblemResultVo resultVo = userRankVo.getProblems().get(problemOrderMap.get(problemId));
            if (ioiCompetition) {
                // IOI：赛中可多次提交，每题取历史最高得分（按通过测试点比例折算百分制）；
                // 同分时保留最早达到该分数的时间用于排序。
                int score = calculateOiScore(submission);
                Integer best = resultVo.getScore();
                resultVo.setSubmitted(true);
                resultVo.setMaxScore(OI_PROBLEM_MAX_SCORE);
                if (best == null || score > best) {
                    resultVo.setScore(score);
                    resultVo.setSolved(score >= OI_PROBLEM_MAX_SCORE);
                    lastImproveTimeMap.put(rankKey, submission.getCreateTime());
                }
                // 首个满分记为 firstSolve，与“一血”广播口径一致
                if (score >= OI_PROBLEM_MAX_SCORE) {
                    firstAcceptedMap.putIfAbsent(problemId, rankKey);
                }
                continue;
            }
            if (oiCompetition) {
                // OI：同一题只保留最后保存的一条，按通过测试点比例折算百分制
                resultVo.setSubmitted(true);
                resultVo.setScore(calculateOiScore(submission));
                resultVo.setMaxScore(OI_PROBLEM_MAX_SCORE);
                resultVo.setSolved(isFullOiScore(submission));
                continue;
            }
            if (Boolean.TRUE.equals(resultVo.getSolved())) {
                continue;
            }
            if (STATUS_ACCEPTED.equals(submission.getStatus())) {
                int solveMinutes = calculateSolveMinutes(competition.getBeginTime(), submission.getCreateTime());
                resultVo.setSolved(true);
                resultVo.setSolveMinutes(solveMinutes);
                resultVo.setSolveTime(formatSolveTime(solveMinutes));
                firstAcceptedMap.putIfAbsent(problemId, rankKey);
            } else if (isFinishedWrongSubmission(submission.getStatus())) {
                resultVo.setWrongCount((resultVo.getWrongCount() == null ? 0 : resultVo.getWrongCount()) + 1);
            }
        }

        for (Map.Entry<Long, String> firstAccepted : firstAcceptedMap.entrySet()) {
            CompetitionRanklistVo.UserRankVo userRankVo = userMap.get(firstAccepted.getValue());
            if (userRankVo == null || !problemOrderMap.containsKey(firstAccepted.getKey())) {
                continue;
            }
            CompetitionRanklistVo.ProblemResultVo resultVo = userRankVo.getProblems().get(problemOrderMap.get(firstAccepted.getKey()));
            resultVo.setFirstSolve(true);
        }

        for (CompetitionRanklistVo.UserRankVo userRankVo : userMap.values()) {
            int passCount = 0;
            int penaltyTime = 0;
            for (CompetitionRanklistVo.ProblemResultVo resultVo : userRankVo.getProblems()) {
                if (scoredCompetition) {
                    passCount += resultVo.getScore() == null ? 0 : resultVo.getScore();
                    continue;
                }
                if (Boolean.TRUE.equals(resultVo.getSolved())) {
                    passCount++;
                    penaltyTime += (resultVo.getSolveMinutes() == null ? 0 : resultVo.getSolveMinutes())
                            + (resultVo.getWrongCount() == null ? 0 : resultVo.getWrongCount()) * 20;
                }
            }
            userRankVo.setPassCount(passCount);
            userRankVo.setPenaltyTime(penaltyTime);
        }
        List<CompetitionRanklistVo.UserRankVo> rankUsers = new ArrayList<>(userMap.values());
        rankUsers.sort((a, b) -> {
            int passCompare = Integer.compare(
                    b.getPassCount() == null ? 0 : b.getPassCount(),
                    a.getPassCount() == null ? 0 : a.getPassCount()
            );
            if (passCompare != 0) {
                return passCompare;
            }
            int penaltyCompare = Integer.compare(
                    a.getPenaltyTime() == null ? 0 : a.getPenaltyTime(),
                    b.getPenaltyTime() == null ? 0 : b.getPenaltyTime()
            );
            if (penaltyCompare != 0) {
                return penaltyCompare;
            }
            if (ioiCompetition) {
                // IOI 同分：先达到当前总分的人排在前面
                String timeA = lastImproveTimeMap.get(rankKeyOf(a, teamCompetition));
                String timeB = lastImproveTimeMap.get(rankKeyOf(b, teamCompetition));
                if (timeA != null && timeB != null) {
                    int timeCompare = timeA.compareTo(timeB);
                    if (timeCompare != 0) {
                        return timeCompare;
                    }
                } else if (timeA != null) {
                    return -1;
                } else if (timeB != null) {
                    return 1;
                }
            }
            long idA = a.getId() == null ? 0L : a.getId();
            long idB = b.getId() == null ? 0L : b.getId();
            return Long.compare(idA, idB);
        });

        CompetitionRanklistVo ranklist = new CompetitionRanklistVo();
        ranklist.setProblems(problemRanks);
        ranklist.setUsers(rankUsers);
        // 结束后的榜单仍有异步变化：ACM 尾单判题、OI 赛后统一结算。
        // 把“还在评测中”和“OI 是否已结算”一并返回，前端据此决定是否继续轮询。
        ranklist.setSettled(Boolean.TRUE.equals(competition.getIsSettled()));
        Long pendingCount = submissionMapper.selectCount(new QueryWrapper<Submission>()
                .eq("competition_id", competitionId)
                .in("status", STATUS_PENDING, STATUS_JUDGING));
        ranklist.setPendingCount(pendingCount == null ? 0L : pendingCount);
        return ranklist;
    }

    @Override
    public List<CompetitionRanklistVo.SubmissionRankVo> getRanklistSubmissions(Long competitionId, Long userId) {
        Competition competition = this.baseMapper.selectById(competitionId);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        boolean teamCompetition = "TEAM".equalsIgnoreCase(competition.getParticipantType());
        List<CompetitionRanklistVo.ProblemRankVo> problemRanks = loadProblemRanks(competitionId);
        Map<Long, String> problemLabelMap = new HashMap<>();
        for (CompetitionRanklistVo.ProblemRankVo problemRank : problemRanks) {
            problemLabelMap.put(problemRank.getId(), problemRank.getLabel());
        }

        QueryWrapper<Submission> submissionWrapper = new QueryWrapper<>();
        submissionWrapper.eq("competition_id", competitionId)
                .select("id", "problem_id", "status", "create_time", "snowflake_id", "pass_count", "test_count")
                .orderByAsc("create_time").orderByAsc("snowflake_id").orderByAsc("id");
        if (teamCompetition) {
            submissionWrapper.eq("team_id", userId);
        } else {
            submissionWrapper.eq("user_id", userId);
        }
        List<CompetitionRanklistVo.SubmissionRankVo> result = new ArrayList<>();
        for (Submission submission : submissionMapper.selectList(submissionWrapper)) {
            if (!problemLabelMap.containsKey(submission.getProblemId())) {
                continue;
            }
            CompetitionRanklistVo.SubmissionRankVo submissionRankVo = new CompetitionRanklistVo.SubmissionRankVo();
            submissionRankVo.setId(submission.getSnowflakeId() != null ? submission.getSnowflakeId() : submission.getId());
            submissionRankVo.setProblemId(submission.getProblemId());
            submissionRankVo.setProblemLabel(problemLabelMap.get(submission.getProblemId()));
            submissionRankVo.setStatus(submission.getStatus());
            submissionRankVo.setResult(toSubmissionResult(submission.getStatus()));
            submissionRankVo.setSubmitTime(submission.getCreateTime());
            submissionRankVo.setPassCount(submission.getPassCount());
            submissionRankVo.setTestCount(submission.getTestCount());
            // 只有判题完成的提交才有得分；OI 的“已保存/等待中”等保持原状态展示
            if (isJudgedStatus(submission.getStatus())) {
                submissionRankVo.setScore(calculateOiScore(submission));
            }
            int submitMinutes = calculateSolveMinutes(competition.getBeginTime(), submission.getCreateTime());
            submissionRankVo.setSubmitMinutes(submitMinutes);
            submissionRankVo.setDisplayTime(formatSolveTime(submitMinutes));
            result.add(submissionRankVo);
        }
        return result;
    }

    /**
     * 结算：以 submission 表为准重算题目/用户统计并覆盖写入。
     * 幂等，可由定时任务反复执行；不依赖 Redis，Redis 丢失不会造成数据归零。
     */
    @Override
    public void settleStats(Long competitionId) {
        Competition competition = this.baseMapper.selectById(competitionId);
        if (competition == null) {
            return;
        }
        // 结算是写统计，必须基于最新提交重算，不能读可能滞后几秒的缓存
        CompetitionRanklistVo ranklist = buildRanklist(competitionId);
        List<CompetitionRanklistVo.ProblemRankVo> problems = ranklist.getProblems();
        if (problems == null || problems.isEmpty()) {
            return;
        }
        List<CompetitionProblemStatVo> problemStats = problems.stream()
                .map(p -> new CompetitionProblemStatVo(
                        p.getId(),
                        p.getPassCount() == null ? 0 : p.getPassCount(),
                        p.getSubmitCount() == null ? 0 : p.getSubmitCount()))
                .collect(Collectors.toList());
        competitionProblemService.batchUpdateCounts(competitionId, problemStats);

        // competition_user 是个人维度；团队赛榜单按队伍聚合，不写用户表
        if ("TEAM".equalsIgnoreCase(competition.getParticipantType())) {
            return;
        }
        List<CompetitionRanklistVo.UserRankVo> users = ranklist.getUsers();
        if (users == null || users.isEmpty()) {
            return;
        }
        List<Long> uids = users.stream()
                .map(CompetitionRanklistVo.UserRankVo::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (uids.isEmpty()) {
            return;
        }
        // competition_user.user_id 有外键，过滤已删除用户，避免整批更新失败
        Map<Long, String> existingUserNames = new HashMap<>();
        for (int i = 0; i < uids.size(); i += SETTLE_BATCH_SIZE) {
            List<Long> chunk = uids.subList(i, Math.min(i + SETTLE_BATCH_SIZE, uids.size()));
            for (User user : userService.getUsersByIds(chunk)) {
                if (user != null && user.getId() != null) {
                    existingUserNames.put(user.getId(), user.getName());
                }
            }
        }
        List<CompetitionUser> rows = new ArrayList<>();
        for (CompetitionRanklistVo.UserRankVo userRankVo : users) {
            Long userId = userRankVo.getId();
            if (userId == null || !existingUserNames.containsKey(userId)) {
                continue;
            }
            String name = existingUserNames.get(userId);
            if (name == null) {
                name = userRankVo.getName() == null ? "" : userRankVo.getName();
            }
            rows.add(CompetitionUser.builder()
                    .competitionId(competitionId)
                    .userId(userId)
                    .passCount(userRankVo.getPassCount() == null ? 0 : userRankVo.getPassCount())
                    .penaltyTime(userRankVo.getPenaltyTime() == null ? 0 : userRankVo.getPenaltyTime())
                    .name(name)
                    .build());
        }
        for (int i = 0; i < rows.size(); i += SETTLE_BATCH_SIZE) {
            competitionUserService.batchUpsertUserStats(rows.subList(i, Math.min(i + SETTLE_BATCH_SIZE, rows.size())));
        }
    }

    @Override
    public void reopenSettlement(Long competitionId) {
        if (competitionId == null || competitionId <= 0) {
            return;
        }
        // 只有已结算的比赛才需要翻回未结算；正常比赛期间是空更新，不会产生额外负担。
        // 这样即使某条“已保存”记录晚于结算收尾检查才落库，也会被下一轮结算重新扫描到。
        this.update(new LambdaUpdateWrapper<Competition>()
                .eq(Competition::getId, competitionId)
                .eq(Competition::getRule, "OI")
                .eq(Competition::getIsSettled, true)
                .set(Competition::getIsSettled, false));
    }

    private CompetitionRanklistVo.UserRankVo createEmptyRankUser(Long id, String name,
                                                                 List<CompetitionRanklistVo.ProblemRankVo> problems) {
        CompetitionRanklistVo.UserRankVo userRankVo = new CompetitionRanklistVo.UserRankVo();
        userRankVo.setId(id);
        userRankVo.setName(name);
        userRankVo.setPassCount(0);
        userRankVo.setPenaltyTime(0);
        for (CompetitionRanklistVo.ProblemRankVo problem : problems) {
            CompetitionRanklistVo.ProblemResultVo resultVo = new CompetitionRanklistVo.ProblemResultVo();
            resultVo.setProblemId(problem.getId());
            userRankVo.getProblems().add(resultVo);
        }
        return userRankVo;
    }

    private String getTeamRankKey(Long teamId) {
        return "TEAM:" + teamId;
    }

    private String rankKeyOf(CompetitionRanklistVo.UserRankVo user, boolean teamCompetition) {
        return teamCompetition ? getTeamRankKey(user.getId()) : userRankKey(user.getId());
    }

    private String userRankKey(Long userId) {
        return "U" + userId;
    }

    /**
     * 展开提交明细时使用的简短结果标记。
     * 未出结果的提交不能一律显示成 WA，否则“等待评测 / 评测中 / OI 已保存”会被误读成答错。
     */
    private String toSubmissionResult(String status) {
        if (STATUS_ACCEPTED.equals(status)) {
            return "AC";
        }
        if (STATUS_PENDING.equals(status)) {
            return "PENDING";
        }
        if (STATUS_JUDGING.equals(status)) {
            return "JUDGING";
        }
        if (STATUS_SAVED.equals(status)) {
            return "SAVED";
        }
        return "WA";
    }

    private boolean isJudgedStatus(String status) {
        return status != null
                && !STATUS_SAVED.equals(status)
                && !STATUS_PENDING.equals(status)
                && !STATUS_JUDGING.equals(status)
                && !STATUS_JUDGE_ERROR.equals(status);
    }

    private boolean isFinishedWrongSubmission(String status) {
        return isJudgedStatus(status) && !STATUS_ACCEPTED.equals(status);
    }

    private boolean isFullOiScore(Submission submission) {
        return submission.getTestCount() != null && submission.getTestCount() > 0
                && submission.getPassCount() != null
                && submission.getPassCount() >= submission.getTestCount();
    }

    private int calculateOiScore(Submission submission) {
        if (submission.getTestCount() == null || submission.getTestCount() <= 0) {
            return 0;
        }
        int pass = submission.getPassCount() == null ? 0 : submission.getPassCount();
        return (int) Math.round(Math.min(pass, submission.getTestCount()) * 100.0 / submission.getTestCount());
    }

    private int calculateSolveMinutes(String beginTime, String submitTime) {
        if (beginTime == null || submitTime == null) {
            return 0;
        }
        LocalDateTime begin = DateTimeUtils.parseOrNull(beginTime);
        LocalDateTime submit = DateTimeUtils.parseOrNull(submitTime);
        if (begin == null || submit == null) {
            return 0;
        }
        long seconds = java.time.Duration.between(begin, submit).getSeconds();
        return (int) Math.max(0, seconds / 60);
    }

    private String formatSolveTime(Integer minutes) {
        if (minutes == null) {
            return "";
        }
        return (minutes / 60) + ":" + String.format("%02d", minutes % 60);
    }

    @Override
    public void judgeIsOpenById(String now, Long id) {
        QueryWrapper<Competition> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("begin_time,end_time")
                .eq("id", id);

        Competition competition = this.baseMapper.selectOne(queryWrapper);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }

        LocalDateTime nowDateTime = DateTimeUtils.parseOrNull(now);
        LocalDateTime beginDateTime = DateTimeUtils.parseOrNull(competition.getBeginTime());
        LocalDateTime endDateTime = DateTimeUtils.parseOrNull(competition.getEndTime());
        if (nowDateTime == null || beginDateTime == null || endDateTime == null) {
            throw new BusinessException("比赛时间配置异常");
        }
        if (nowDateTime.isBefore(beginDateTime)) {
            throw new BusinessException("比赛暂未开始，请遵守规则");
        }
        if (nowDateTime.isAfter(endDateTime)) {
            throw new BusinessException("比赛已结束，无法提交题目");
        }
    }

    @Override
    public void judgeIsEndById(String now,Long id) {
        QueryWrapper<Competition> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("end_time")
                .eq("id", id);

        Competition competition = this.baseMapper.selectOne(queryWrapper);
        if (competition == null) {
            throw new BusinessException("比赛不存在");
        }
        LocalDateTime nowDateTime = DateTimeUtils.parseOrNull(now);
        LocalDateTime endDateTime = DateTimeUtils.parseOrNull(competition.getEndTime());
        if (nowDateTime == null || endDateTime == null) {
            throw new BusinessException("比赛时间配置异常");
        }
        if (nowDateTime.isAfter(endDateTime)) {
            throw new BusinessException("比赛已结束，无法提交题目");
        }
    }

    @Override
    @Transactional
    public void deleteCompetition(Long id) {
        competitionUserService.deleteCompetition(id);
        competitionProblemService.deleteCompetition(id);
        submissionService.deleteSubmissionsByCompetitionId(id);
        userSolvedProblemService.deleteCompetition(id);
        this.removeById(id);
        invalidateRanklistCache(id);
    }

    @Override
    public void addNumber(Long id) {
        addNumber(id, 1);
    }

    @Override
    public void addNumber(Long id, int delta) {
        if (delta <= 0) {
            return;
        }
        LambdaUpdateWrapper<Competition> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.setSql("number = number + " + delta)
                .eq(Competition::getId, id);
        this.update(updateWrapper);
    }

    @Override
    public Long getCompetitionCount() {
        return this.count();
    }
}
