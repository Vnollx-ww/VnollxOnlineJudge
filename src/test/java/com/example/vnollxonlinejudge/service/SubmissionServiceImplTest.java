package com.example.vnollxonlinejudge.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.vnollxonlinejudge.convert.SubmissionConvert;
import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.submission.SubmissionVo;
import com.example.vnollxonlinejudge.service.serviceImpl.SubmissionServiceImpl;
import com.example.vnollxonlinejudge.websocket.CompetitionFirstBloodWebSocketHandler;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubmissionServiceImplTest {

    @Mock private ProblemService problemService;
    @Mock private RedisService redisService;
    @Mock private UserService userService;
    @Mock private CompetitionUserService competitionUserService;
    @Mock private CompetitionService competitionService;
    @Mock private CompetitionAccessService competitionAccessService;
    @Mock private PermissionService permissionService;
    @Mock private CompetitionTeamService competitionTeamService;
    @Mock private UserTagService userTagService;
    @Mock private ProblemTagService problemTagService;
    @Mock private SubmissionConvert submissionConvert;
    @Mock private CompetitionFirstBloodWebSocketHandler firstBloodHandler;
    @Mock private CompetitionProblemService competitionProblemService;
    @Mock private UserSolvedProblemService userSolvedProblemService;
    @Mock private SubmissionMapper submissionMapper;

    private SubmissionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SubmissionServiceImpl(problemService, redisService, userService,
                competitionUserService, competitionService, competitionAccessService, permissionService,
                competitionTeamService, userTagService, problemTagService, submissionConvert,
                firstBloodHandler, competitionProblemService, userSolvedProblemService);
        ReflectionTestUtils.setField(service, "baseMapper", submissionMapper);
    }

    @Test
    void nonCompetitionSubmissionCodeIsVisible() {
        Submission submission = submission(1L, 7L, 0L, "code");
        when(submissionMapper.selectById(1L)).thenReturn(submission);

        SubmissionVo vo = service.getSubmissionById(1L, 8L);

        assertThat(vo.getCode()).isEqualTo("code");
    }

    @Test
    void competitionSubmissionCodeIsHiddenFromOtherUsers() {
        Submission submission = submission(1L, 7L, 5L, "secret");
        when(submissionMapper.selectById(1L)).thenReturn(submission);

        SubmissionVo vo = service.getSubmissionById(1L, 8L);

        assertThat(vo.getCode()).isNull();
        verify(competitionAccessService).requireAccess(5L, 8L);
    }

    @Test
    void competitionSubmissionCodeIsVisibleToOwnerAndViewAll() {
        Submission submission = submission(1L, 7L, 5L, "secret");
        when(submissionMapper.selectById(1L)).thenReturn(submission);

        assertThat(service.getSubmissionById(1L, 7L).getCode()).isEqualTo("secret");

        when(permissionService.hasPermission(8L, "submission:view_all")).thenReturn(true);
        assertThat(service.getSubmissionById(1L, 8L).getCode()).isEqualTo("secret");
    }

    @Test
    void anonymousNonCompetitionListIsRejected() {
        assertThatThrownBy(() -> service.getSubmissionList(new SubmissionQuery(), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("登录");
    }

    @Test
    void listNormalizesPageSizeAndMasksCompetitionCode() {
        Submission other = submission(1L, 7L, 5L, "secret");
        when(submissionConvert.toVoList(anyList())).thenAnswer(invocation -> {
            List<Submission> records = invocation.getArgument(0);
            return records.stream().map(SubmissionVo::new).toList();
        });
        when(submissionMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<Submission> page = invocation.getArgument(0);
            page.setRecords(List.of(other));
            page.setTotal(1);
            return page;
        });

        SubmissionQuery query = new SubmissionQuery();
        query.setCompetitionId(5L);
        query.setPageSize(1000);
        List<SubmissionVo> result = service.getSubmissionList(query, 8L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCode()).isNull();
        ArgumentCaptor<Page<Submission>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(submissionMapper).selectPage(pageCaptor.capture(), any());
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(100);
    }

    @Test
    void listKeepsOwnerCodeInCompetition() {
        Submission mine = submission(1L, 7L, 5L, "secret");
        when(submissionConvert.toVoList(anyList())).thenAnswer(invocation -> {
            List<Submission> records = invocation.getArgument(0);
            return records.stream().map(SubmissionVo::new).toList();
        });
        when(submissionMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<Submission> page = invocation.getArgument(0);
            page.setRecords(List.of(mine));
            page.setTotal(1);
            return page;
        });

        SubmissionQuery query = new SubmissionQuery();
        query.setCompetitionId(5L);
        query.setPageNum(1);
        query.setPageSize(10);

        assertThat(service.getSubmissionList(query, 7L).get(0).getCode()).isEqualTo("secret");
    }

    @Test
    void removedLanguagesFallBackToCpp() {
        when(submissionMapper.insert(any(Submission.class))).thenReturn(1);
        Submission submission = Submission.builder()
                .language("go")
                .status("答案正确")
                .build();

        service.addSubmission(submission);

        assertThat(submission.getLanguage()).isEqualTo("C++");
    }

    @Test
    void nonCompetitionWrongSubmissionAfterAcceptedStillCounts() {
        when(problemService.getProblemTitleRow(10L)).thenReturn(
                com.example.vnollxonlinejudge.model.entity.Problem.builder()
                        .id(10L).title("P").build());
        when(problemService.isSolved(10L, 7L, 0L)).thenReturn(true);

        com.example.vnollxonlinejudge.model.entity.JudgeInfo info =
                com.example.vnollxonlinejudge.model.entity.JudgeInfo.builder()
                        .userId(7L).problemId(10L).competitionId(0L).snowflakeId(1L).build();
        service.processSubmission(info, "答案错误");

        verify(userService).updateSubmitCount(7L, 0);
        verify(problemService).updatePassCount(10L, 0);
        verify(problemTagService, org.mockito.Mockito.never()).getTagNames(10L);
    }

    @Test
    void oiSaveReopensSettlementAfterPersisting() {
        Submission submission = Submission.builder()
                .competitionId(5L)
                .problemId(10L)
                .userId(7L)
                .code("new code")
                .language("C++")
                .status("已保存")
                .build();

        service.saveOiSubmission(submission);

        assertThat(submission.getOiDedupKey()).isEqualTo("5:10:U7");
        verify(competitionService).reopenSettlement(5L);
    }

    @Test
    void listKeepsPassCountForIoiCompetition() {
        when(competitionAccessService.requireAccess(5L, 8L)).thenReturn(ioiCompetition());
        when(submissionConvert.toVoListKeepingJudgeDetail(anyList())).thenAnswer(invocation -> {
            List<Submission> records = invocation.getArgument(0);
            return records.stream().map(s -> new SubmissionVo(s, true)).toList();
        });
        when(submissionMapper.selectPage(any(Page.class), any())).thenAnswer(invocation -> {
            Page<Submission> page = invocation.getArgument(0);
            page.setRecords(List.of(Submission.builder()
                    .id(1L)
                    .competitionId(5L)
                    .userId(7L)
                    .problemId(10L)
                    .status("答案错误")
                    .passCount(6)
                    .testCount(10)
                    .code("secret")
                    .build()));
            page.setTotal(1);
            return page;
        });

        SubmissionQuery query = new SubmissionQuery();
        query.setCompetitionId(5L);
        query.setPageNum(1);
        query.setPageSize(10);

        List<SubmissionVo> result = service.getSubmissionList(query, 8L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPassCount()).isEqualTo(6);
        assertThat(result.get(0).getTestCount()).isEqualTo(10);
    }

    @Test
    void getCountChecksCompetitionAccess() {
        when(submissionMapper.selectCount(any())).thenReturn(0L);

        SubmissionQuery query = new SubmissionQuery();
        query.setCompetitionId(5L);
        assertThat(service.getCount(query, 7L)).isZero();

        verify(competitionAccessService).requireAccess(5L, 7L);
    }

    private Submission submission(Long id, Long userId, Long competitionId, String code) {
        return Submission.builder()
                .id(id)
                .userId(userId)
                .competitionId(competitionId)
                .problemId(10L)
                .status("答案正确")
                .code(code)
                .build();
    }

    private Competition ioiCompetition() {
        Competition competition = new Competition();
        competition.setId(5L);
        competition.setParticipantType("INDIVIDUAL");
        competition.setRule("IOI");
        return competition;
    }
}
