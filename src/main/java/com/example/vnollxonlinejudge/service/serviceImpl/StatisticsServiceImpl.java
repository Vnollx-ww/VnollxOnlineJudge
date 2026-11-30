package com.example.vnollxonlinejudge.service.serviceImpl;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.mapper.UserSolvedProblemMapper;
import com.example.vnollxonlinejudge.model.entity.PracticeProblem;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.entity.UserSolvedProblem;
import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.practice.PracticeVo;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.model.vo.statistics.DailySubmissionVO;
import com.example.vnollxonlinejudge.model.vo.statistics.ProblemSolvedCountVo;
import com.example.vnollxonlinejudge.model.vo.statistics.ErrorPatternStatVO;
import com.example.vnollxonlinejudge.model.vo.statistics.LanguageStatVO;
import com.example.vnollxonlinejudge.model.vo.statistics.LearningAnalyticsVO;
import com.example.vnollxonlinejudge.model.vo.statistics.PlatformStatsVO;
import com.example.vnollxonlinejudge.model.vo.statistics.PracticeProgressItemVO;
import com.example.vnollxonlinejudge.model.vo.statistics.SolvedProblemItemVO;
import com.example.vnollxonlinejudge.model.vo.statistics.TeachingProgressVO;
import com.example.vnollxonlinejudge.service.CompetitionService;
import com.example.vnollxonlinejudge.service.PracticeProblemService;
import com.example.vnollxonlinejudge.service.PracticeService;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.service.ProblemTagService;
import com.example.vnollxonlinejudge.service.StatisticsService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class StatisticsServiceImpl implements StatisticsService {

    private final SubmissionMapper submissionMapper;
    private final UserSolvedProblemMapper userSolvedProblemMapper;
    private final SubmissionService submissionService;
    private final UserService userService;
    private final ProblemService problemService;
    private final ProblemTagService problemTagService;
    private final CompetitionService competitionService;
    private final PracticeService practiceService;
    private final PracticeProblemService practiceProblemService;

    @Autowired
    public StatisticsServiceImpl(SubmissionMapper submissionMapper,
                                 UserSolvedProblemMapper userSolvedProblemMapper,
                                 SubmissionService submissionService,
                                 UserService userService,
                                 ProblemService problemService,
                                 ProblemTagService problemTagService,
                                 CompetitionService competitionService,
                                 PracticeService practiceService,
                                 PracticeProblemService practiceProblemService) {
        this.submissionMapper = submissionMapper;
        this.userSolvedProblemMapper = userSolvedProblemMapper;
        this.submissionService = submissionService;
        this.userService = userService;
        this.problemService = problemService;
        this.problemTagService = problemTagService;
        this.competitionService = competitionService;
        this.practiceService = practiceService;
        this.practiceProblemService = practiceProblemService;
    }

    @Override
    public List<ErrorPatternStatVO> getErrorPatternStats() {
        List<ErrorPatternStatVO> list = submissionMapper.countByStatus();
        return list != null ? list : new ArrayList<>();
    }

    @Override
    public PlatformStatsVO getPlatformStats(int days) {
        long problemCount = problemService.getCount(null, null, true);
        long userCount = userService.getCount();
        long submissionCount = submissionService.getCount(new SubmissionQuery(), null);
        long competitionCount = competitionService.getCompetitionCount();

        String startDate = LocalDate.now().minusDays(Math.max(1, days)).format(DateTimeFormatter.ISO_LOCAL_DATE);
        List<DailySubmissionVO> dailySubmissions = submissionMapper.countByDate(startDate);
        if (dailySubmissions == null) {
            dailySubmissions = new ArrayList<>();
        }

        List<LanguageStatVO> languageDistribution = submissionMapper.countByLanguage();
        if (languageDistribution == null) {
            languageDistribution = new ArrayList<>();
        }

        return PlatformStatsVO.builder()
                .problemCount(problemCount)
                .userCount(userCount)
                .submissionCount(submissionCount)
                .competitionCount(competitionCount)
                .dailySubmissions(dailySubmissions)
                .languageDistribution(languageDistribution)
                .build();
    }

    @Override
    public LearningAnalyticsVO getLearningAnalytics(Long userId, int days) {
        if (userId == null) {
            throw new BusinessException("请指定用户或登录后查看");
        }
        User user = userService.getUserEntityById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        long totalSolved = 0;
        long totalSubmit = user.getSubmitCount() != null ? user.getSubmitCount().longValue() : 0;
        List<UserSolvedProblem> solvedList = userService.getSolveProblem(userId);
        if (solvedList != null) {
            totalSolved = solvedList.size();
        }
        double passRate = totalSubmit > 0
                ? (100.0 * (user.getPassCount() != null ? user.getPassCount().longValue() : 0) / totalSubmit)
                : 0.0;

        String startDate = LocalDate.now().minusDays(Math.max(1, days)).format(DateTimeFormatter.ISO_LOCAL_DATE);
        List<DailySubmissionVO> dailySubmissions = submissionMapper.countByDateAndUser(startDate, userId);
        if (dailySubmissions == null) {
            dailySubmissions = new ArrayList<>();
        }

        List<SolvedProblemItemVO> solvedProblems = new ArrayList<>();
        if (solvedList != null && !solvedList.isEmpty()) {
            List<Long> solvedProblemIds = solvedList.stream()
                    .map(UserSolvedProblem::getProblemId)
                    .distinct()
                    .toList();
            Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(solvedProblemIds);
            Map<Long, List<String>> tagsMap = problemTagService.getTagNamesByProblemIds(solvedProblemIds);
            for (UserSolvedProblem usp : solvedList) {
                ProblemBasicVo basic = basicMap.get(usp.getProblemId());
                solvedProblems.add(new SolvedProblemItemVO(
                        usp.getProblemId(),
                        basic != null ? basic.getTitle() : "",
                        basic != null ? basic.getDifficulty() : null,
                        tagsMap.getOrDefault(usp.getProblemId(), Collections.emptyList())
                ));
            }
        }

        return LearningAnalyticsVO.builder()
                .userId(userId)
                .userName(user.getName())
                .totalSolved(totalSolved)
                .totalSubmit(totalSubmit)
                .passRate(Math.round(passRate * 10) / 10.0)
                .dailySubmissions(dailySubmissions)
                .solvedProblems(solvedProblems)
                .build();
    }

    @Override
    public List<TeachingProgressVO> getTeachingProgress(Long practiceId) {
        List<TeachingProgressVO> result = new ArrayList<>();
        List<PracticeVo> practices;
        if (practiceId != null) {
            PracticeVo one = practiceService.getPracticeById(practiceId, null);
            practices = one != null ? List.of(one) : Collections.emptyList();
        } else {
            practices = practiceService.getPracticeList(1, 500, null);
        }
        List<Long> practiceIds = practices.stream()
                .map(PracticeVo::getId)
                .toList();
        List<PracticeProblem> allLinks = practiceProblemService.getProblemListByPracticeIds(practiceIds);
        Map<Long, List<PracticeProblem>> linksByPractice = allLinks.stream()
                .collect(Collectors.groupingBy(PracticeProblem::getPracticeId));
        Set<Long> allProblemIds = allLinks.stream()
                .map(PracticeProblem::getProblemId)
                .collect(Collectors.toCollection(HashSet::new));
        Map<Long, ProblemBasicVo> basicMap = problemService.getProblemBasicMap(allProblemIds);
        Map<Long, Long> solvedCountMap = allProblemIds.isEmpty()
                ? Map.of()
                : userSolvedProblemMapper.countDistinctUsersByProblemIds(allProblemIds)
                        .stream()
                        .collect(Collectors.toMap(ProblemSolvedCountVo::getProblemId,
                                item -> item.getSolvedCount() == null ? 0L : item.getSolvedCount(),
                                (a, b) -> a));

        for (PracticeVo p : practices) {
            List<PracticeProgressItemVO> progressList = new ArrayList<>();
            for (PracticeProblem pp : linksByPractice.getOrDefault(p.getId(), List.of())) {
                ProblemBasicVo basic = basicMap.get(pp.getProblemId());
                progressList.add(new PracticeProgressItemVO(
                        pp.getProblemId(),
                        basic != null ? basic.getTitle() : "题目#" + pp.getProblemId(),
                        solvedCountMap.getOrDefault(pp.getProblemId(), 0L)
                ));
            }
            result.add(TeachingProgressVO.builder()
                    .practiceId(p.getId())
                    .practiceTitle(p.getTitle())
                    .totalProblems(progressList.size())
                    .problemProgressList(progressList)
                    .build());
        }
        return result;
    }
}
