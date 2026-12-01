package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.mapper.CompetitionTeamMapper;
import com.example.vnollxonlinejudge.mapper.CompetitionTeamMemberMapper;
import com.example.vnollxonlinejudge.mapper.ProblemMapper;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionRanklistVo;
import com.example.vnollxonlinejudge.service.serviceImpl.CompetitionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionServiceImplTest {

    @Mock private CompetitionUserService competitionUserService;
    @Mock private CompetitionProblemService competitionProblemService;
    @Mock private UserSolvedProblemService userSolvedProblemService;
    @Mock private SubmissionService submissionService;
    @Mock private SubmissionMapper submissionMapper;
    @Mock private ProblemMapper problemMapper;
    @Mock private CompetitionTeamMapper competitionTeamMapper;
    @Mock private CompetitionTeamMemberMapper competitionTeamMemberMapper;
    @Mock private CompetitionTeamService competitionTeamService;
    @Mock private UserService userService;
    @Mock private CompetitionMapper competitionMapper;
    @Mock private RedisService redisService;

    private CompetitionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompetitionServiceImpl(competitionUserService, competitionProblemService,
                userSolvedProblemService, submissionService, submissionMapper, problemMapper,
                competitionTeamMapper, competitionTeamMemberMapper, competitionTeamService, userService,
                redisService, new com.fasterxml.jackson.databind.ObjectMapper());
        ReflectionTestUtils.setField(service, "baseMapper", competitionMapper);
    }

    @Test
    void createRequiresPasswordWhenProtectionEnabled() {
        assertThatThrownBy(() -> service.createCompetition(
                "t", "d", "2026-01-01 00:00:00", "2026-01-02 00:00:00", "", true, "INDIVIDUAL", "ACM"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createStoresPasswordOnlyWhenEnabled() {
        when(competitionMapper.insert(any(Competition.class))).thenReturn(1);

        service.createCompetition("t", "d", "2026-01-01 00:00:00", "2026-01-02 00:00:00",
                "secret", true, "TEAM", "ACM");

        ArgumentCaptor<Competition> captor = ArgumentCaptor.forClass(Competition.class);
        verify(competitionMapper).insert(captor.capture());
        assertThat(captor.getValue().getPassword()).isEqualTo("secret");
        assertThat(captor.getValue().getNeedPassword()).isTrue();
        assertThat(captor.getValue().getParticipantType()).isEqualTo("TEAM");
    }

    @Test
    void createDiscardsPasswordWhenProtectionDisabled() {
        when(competitionMapper.insert(any(Competition.class))).thenReturn(1);

        service.createCompetition("t", "d", "2026-01-01 00:00:00", "2026-01-02 00:00:00",
                "secret", false, null, "ACM");

        ArgumentCaptor<Competition> captor = ArgumentCaptor.forClass(Competition.class);
        verify(competitionMapper).insert(captor.capture());
        assertThat(captor.getValue().getPassword()).isNull();
        assertThat(captor.getValue().getParticipantType()).isEqualTo("INDIVIDUAL");
    }

    @Test
    void updateWithBlankPasswordKeepsExistingPassword() {
        Competition existing = competition("old");
        when(competitionMapper.selectById(1L)).thenReturn(existing);
        when(competitionMapper.updateById(any(Competition.class))).thenReturn(1);

        service.updateCompetition(1L, "t2", "d2", "2026-01-01 00:00:00",
                "2026-01-02 00:00:00", "", true, "INDIVIDUAL", "ACM");

        assertThat(existing.getPassword()).isEqualTo("old");
        verify(competitionMapper).updateById(existing);
    }

    @Test
    void updateRejectsBlankPasswordWhenNoExistingPassword() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(null));

        assertThatThrownBy(() -> service.updateCompetition(1L, "t2", "d2",
                "2026-01-01 00:00:00", "2026-01-02 00:00:00", "", true, "INDIVIDUAL", "ACM"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void oiRanklistUsesTestPointRatioWithoutPenalty() {
        Competition oi = Competition.builder()
                .id(1L)
                .title("OI")
                .beginTime("2026-01-01 00:00:00")
                .endTime("2026-01-02 00:00:00")
                .participantType("INDIVIDUAL")
                .rule("OI")
                .build();
        when(competitionMapper.selectById(1L)).thenReturn(oi);
        when(competitionProblemService.getProblemList(1L)).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.CompetitionProblem.builder()
                        .competitionId(1L).problemId(10L).problemOrder(1).build()));
        when(problemMapper.selectList(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.Problem.builder().id(10L).title("P").build()));
        when(competitionUserService.getUserList(1L)).thenReturn(List.of());
        when(submissionMapper.selectList(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.Submission.builder()
                        .competitionId(1L).problemId(10L).userId(7L).userName("Alice")
                        .status("答案错误").passCount(2).testCount(4)
                        .createTime("2026-01-01 01:00:00").snowflakeId(1L).build()));
        when(userService.getUsersByIds(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.User.builder().id(7L).name("Alice").build()));

        CompetitionRanklistVo ranklist = service.getRanklist(1L);

        assertThat(ranklist.getUsers()).hasSize(1);
        assertThat(ranklist.getUsers().get(0).getPassCount()).isEqualTo(50);
        assertThat(ranklist.getUsers().get(0).getPenaltyTime()).isZero();
        assertThat(ranklist.getUsers().get(0).getProblems().get(0).getScore()).isEqualTo(50);
        assertThat(ranklist.getUsers().get(0).getProblems().get(0).getMaxScore()).isEqualTo(100);
    }

    @Test
    void oiRanklistHidesSavedCodeBeforeSettlement() {
        Competition oi = Competition.builder()
                .id(1L)
                .title("OI")
                .beginTime("2026-01-01 00:00:00")
                .endTime("2026-01-02 00:00:00")
                .participantType("INDIVIDUAL")
                .rule("OI")
                .build();
        when(competitionMapper.selectById(1L)).thenReturn(oi);
        when(competitionProblemService.getProblemList(1L)).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.CompetitionProblem.builder()
                        .competitionId(1L).problemId(10L).problemOrder(1).build()));
        when(problemMapper.selectList(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.Problem.builder().id(10L).title("P").build()));
        when(competitionUserService.getUserList(1L)).thenReturn(List.of());
        when(submissionMapper.selectList(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.Submission.builder()
                        .competitionId(1L).problemId(10L).userId(7L).userName("Alice")
                        .status("已保存")
                        .createTime("2026-01-01 01:00:00").snowflakeId(1L).build()));

        CompetitionRanklistVo ranklist = service.getRanklist(1L);

        assertThat(ranklist.getUsers()).isEmpty();
        assertThat(ranklist.getProblems().get(0).getSubmitCount()).isZero();
        assertThat(ranklist.getProblems().get(0).getPassCount()).isZero();
    }

    @Test
    void updateRejectsTimeChangeAfterCompetitionEnded() {
        when(competitionMapper.selectById(1L)).thenReturn(endedCompetition());

        assertThatThrownBy(() -> service.updateCompetition(1L, "t2", "d2",
                "2000-01-01 00:00:00", "2030-01-01 00:00:00", null, false, "INDIVIDUAL", "ACM"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不能再修改比赛时间");
    }

    @Test
    void updateAllowsOtherFieldsAfterEndedWhenTimeUnchanged() {
        Competition existing = endedCompetition();
        when(competitionMapper.selectById(1L)).thenReturn(existing);
        when(competitionMapper.updateById(any(Competition.class))).thenReturn(1);

        service.updateCompetition(1L, "new title", "d2",
                "2000-01-01 00:00:00", "2000-01-02 00:00:00", null, false, "INDIVIDUAL", "ACM");

        assertThat(existing.getTitle()).isEqualTo("new title");
    }

    @Test
    void updateDisablingProtectionClearsPassword() {
        Competition existing = competition("old");
        when(competitionMapper.selectById(1L)).thenReturn(existing);
        when(competitionMapper.updateById(any(Competition.class))).thenReturn(1);

        service.updateCompetition(1L, "t2", "d2", "2026-01-01 00:00:00",
                "2026-01-02 00:00:00", "ignored", false, "INDIVIDUAL", "ACM");

        assertThat(existing.getPassword()).isNull();
        assertThat(existing.getNeedPassword()).isFalse();
    }

    @Test
    void createWithIoiRuleStoresIoi() {
        when(competitionMapper.insert(any(Competition.class))).thenReturn(1);

        service.createCompetition("t", "d", "2026-01-01 00:00:00",
                "2026-01-02 00:00:00", null, false, "INDIVIDUAL", "IOI");

        ArgumentCaptor<Competition> captor = ArgumentCaptor.forClass(Competition.class);
        verify(competitionMapper).insert(captor.capture());
        assertThat(captor.getValue().getRule()).isEqualTo("IOI");
    }

    @Test
    void ioiRanklistKeepsBestScorePerProblemAndBreaksTiesByImproveTime() {
        Competition ioi = Competition.builder()
                .id(1L)
                .title("IOI")
                .beginTime("2026-01-01 00:00:00")
                .endTime("2026-01-02 00:00:00")
                .participantType("INDIVIDUAL")
                .rule("IOI")
                .build();
        when(competitionMapper.selectById(1L)).thenReturn(ioi);
        when(competitionProblemService.getProblemList(1L)).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.CompetitionProblem.builder()
                        .competitionId(1L).problemId(10L).problemOrder(1).build()));
        when(problemMapper.selectList(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.Problem.builder().id(10L).title("P").build()));
        when(competitionUserService.getUserList(1L)).thenReturn(List.of());
        when(submissionMapper.selectList(any())).thenReturn(List.of(
                // 用户 7：60 -> 80 -> 50，最终应取最高分 80
                submission(7L, "Alice", "2026-01-01 01:00:00", 1L, 6),
                submission(8L, "Bob", "2026-01-01 01:05:00", 2L, 8),
                submission(7L, "Alice", "2026-01-01 01:10:00", 3L, 8),
                submission(7L, "Alice", "2026-01-01 01:20:00", 4L, 5)));
        when(userService.getUsersByIds(any())).thenReturn(List.of(
                com.example.vnollxonlinejudge.model.entity.User.builder().id(7L).name("Alice").build(),
                com.example.vnollxonlinejudge.model.entity.User.builder().id(8L).name("Bob").build()));

        CompetitionRanklistVo ranklist = service.getRanklist(1L);

        assertThat(ranklist.getUsers()).hasSize(2);
        // 同分 80：Bob 在 01:05 达到，Alice 在 01:10 达到，Bob 靠前
        assertThat(ranklist.getUsers().get(0).getId()).isEqualTo(8L);
        assertThat(ranklist.getUsers().get(1).getId()).isEqualTo(7L);
        assertThat(ranklist.getUsers().get(1).getPassCount()).isEqualTo(80);
        assertThat(ranklist.getUsers().get(1).getPenaltyTime()).isZero();
        assertThat(ranklist.getUsers().get(1).getProblems().get(0).getScore()).isEqualTo(80);
        assertThat(ranklist.getUsers().get(1).getProblems().get(0).getMaxScore()).isEqualTo(100);
        assertThat(ranklist.getUsers().get(1).getProblems().get(0).getSolved()).isFalse();
    }

    private com.example.vnollxonlinejudge.model.entity.Submission submission(
            Long userId, String userName, String createTime, Long snowflakeId, int passCount) {
        return com.example.vnollxonlinejudge.model.entity.Submission.builder()
                .competitionId(1L)
                .problemId(10L)
                .userId(userId)
                .userName(userName)
                .status("答案错误")
                .passCount(passCount)
                .testCount(10)
                .createTime(createTime)
                .snowflakeId(snowflakeId)
                .build();
    }

    private Competition competition(String password) {
        return Competition.builder()
                .id(1L)
                .title("old")
                .password(password)
                .needPassword(password != null)
                .beginTime("2026-01-01 00:00:00")
                .endTime("2026-01-02 00:00:00")
                .participantType("INDIVIDUAL")
                .build();
    }

    /** 结束时间固定在过去，测试不依赖当前日期。 */
    private Competition endedCompetition() {
        return Competition.builder()
                .id(1L)
                .title("old")
                .needPassword(false)
                .beginTime("2000-01-01 00:00:00")
                .endTime("2000-01-02 00:00:00")
                .participantType("INDIVIDUAL")
                .build();
    }
}
