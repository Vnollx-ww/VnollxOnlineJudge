package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.judge.SampleRunRequest;
import com.example.vnollxonlinejudge.judge.engine.JudgeEngine;
import com.example.vnollxonlinejudge.model.dto.judge.SubmitCodeDTO;
import com.example.vnollxonlinejudge.model.dto.judge.TestCodeDTO;
import com.example.vnollxonlinejudge.model.entity.CompetitionTeam;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.model.entity.Problem;
import com.example.vnollxonlinejudge.model.entity.Submission;
import com.example.vnollxonlinejudge.model.entity.User;
import com.example.vnollxonlinejudge.model.result.RunResult;
import com.example.vnollxonlinejudge.model.vo.competition.CompetitionVo;
import com.example.vnollxonlinejudge.model.vo.judge.JudgeResultVO;
import com.example.vnollxonlinejudge.producer.JudgeProducer;
import com.example.vnollxonlinejudge.service.serviceImpl.JudgeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JudgeServiceImplTest {

    @Mock private JudgeProducer judgeProducer;
    @Mock private JudgeEngine judgeEngine;
    @Mock private SubmissionService submissionService;
    @Mock private CompetitionUserService competitionUserService;
    @Mock private CompetitionService competitionService;
    @Mock private CompetitionTeamService competitionTeamService;
    @Mock private CompetitionAccessService competitionAccessService;
    @Mock private CompetitionProblemService competitionProblemService;
    @Mock private ProblemService problemService;
    @Mock private UserService userService;

    private JudgeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JudgeServiceImpl(judgeProducer, judgeEngine, submissionService,
                competitionUserService, competitionService, competitionTeamService,
                competitionAccessService, competitionProblemService, problemService, userService);
    }

    @Test
    void submitUsesServerSideUserProblemAndLimits() {
        Problem problem = problem(10L, "Two Sum", 1200, 256);
        when(problemService.getProblemLimits(10L)).thenReturn(problem);
        when(userService.getUserEntityById(7L)).thenReturn(User.builder().id(7L).name("Alice").build());

        JudgeResultVO result = service.judgeSubmission(submit("10", "0"), 7L);

        assertThat(result.getStatus()).isEqualTo("等待评测");
        ArgumentCaptor<Submission> submissionCaptor = ArgumentCaptor.forClass(Submission.class);
        verify(submissionService).addSubmission(submissionCaptor.capture());
        Submission submission = submissionCaptor.getValue();
        assertThat(submission.getUserId()).isEqualTo(7L);
        assertThat(submission.getUserName()).isEqualTo("Alice");
        assertThat(submission.getProblemId()).isEqualTo(10L);
        assertThat(submission.getProblemName()).isEqualTo("Two Sum");
        assertThat(submission.getCompetitionId()).isZero();

        ArgumentCaptor<JudgeInfo> judgeCaptor = ArgumentCaptor.forClass(JudgeInfo.class);
        verify(judgeProducer).sendJudge(eq(1), judgeCaptor.capture());
        assertThat(judgeCaptor.getValue().getTime()).isEqualTo(1200L);
        assertThat(judgeCaptor.getValue().getMemory()).isEqualTo(256L);
        assertThat(judgeCaptor.getValue().getUserId()).isEqualTo(7L);
    }

    @Test
    void submitRejectsInvalidProblemId() {
        assertThatThrownBy(() -> service.judgeSubmission(submit("bad", "0"), 7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("题目参数不合法");
        verify(judgeProducer, never()).sendJudge(anyInt(), any(JudgeInfo.class));
    }

    @Test
    void submitRejectsProblemNotBoundToCompetition() {
        when(competitionProblemService.exists(3L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> service.judgeSubmission(submit("10", "3"), 7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("题目不属于该比赛");
        verify(competitionAccessService).requireAccess(3L, 7L);
    }

    @Test
    void submitChecksCompetitionAccessBeforeQueueing() {
        when(competitionAccessService.requireAccess(3L, 7L))
                .thenThrow(new BusinessException("请输入比赛密码后访问"));

        assertThatThrownBy(() -> service.judgeSubmission(submit("10", "3"), 7L))
                .isInstanceOf(BusinessException.class);
        verify(submissionService, never()).addSubmission(any());
    }

    @Test
    void oiCompetitionOnlySavesCodeWithoutQueueingJudge() {
        CompetitionVo competition = individualCompetition();
        competition.setRule("OI");
        when(competitionService.getCompetitionById(3L)).thenReturn(competition);
        when(competitionProblemService.exists(3L, 10L)).thenReturn(true);
        when(competitionUserService.hasFinishedCompetition(3L, 7L)).thenReturn(false);
        when(problemService.getProblemLimits(10L)).thenReturn(problem(10L, "P", 1000, 128));
        when(userService.getUserEntityById(7L)).thenReturn(User.builder().id(7L).name("Alice").build());
        when(submissionService.normalizeLanguage("cpp")).thenReturn("C++");

        JudgeResultVO result = service.judgeSubmission(submit("10", "3"), 7L);

        assertThat(result.getStatus()).isEqualTo("已保存");
        assertThat(result.getSnowflakeId()).isNotNull();
        ArgumentCaptor<Submission> captor = ArgumentCaptor.forClass(Submission.class);
        verify(submissionService).saveOiSubmission(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo("已保存");
        assertThat(captor.getValue().getLanguage()).isEqualTo("C++");
        assertThat(captor.getValue().getUserId()).isEqualTo(7L);
        verify(competitionUserService).createRecord(3L, 7L, "Alice");
        verify(judgeProducer, never()).sendJudge(anyInt(), any(JudgeInfo.class));
        verify(submissionService, never()).addSubmission(any());
    }

    @Test
    void submitCompetitionEnforcesOpenWindowAndFinishStatus() {
        when(competitionProblemService.exists(3L, 10L)).thenReturn(true);
        when(competitionService.getCompetitionById(3L)).thenReturn(individualCompetition());
        when(competitionUserService.hasFinishedCompetition(3L, 7L)).thenReturn(false);
        when(problemService.getProblemLimits(10L)).thenReturn(problem(10L, "P", 1000, 128));
        when(userService.getUserEntityById(7L)).thenReturn(User.builder().id(7L).name("Alice").build());

        service.judgeSubmission(submit("10", "3"), 7L);

        verify(competitionAccessService).requireAccess(3L, 7L);
        verify(competitionService).judgeIsOpenById(any(String.class), eq(3L));
        verify(competitionUserService).hasFinishedCompetition(3L, 7L);
        verify(submissionService).addSubmission(any());
    }

    @Test
    void testRunsWithDatabaseLimits() {
        when(problemService.getProblemLimits(10L)).thenReturn(problem(10L, "P", 1500, 512));
        RunResult runResult = new RunResult();
        runResult.setStatus("答案正确");
        runResult.setPassCount(2);
        runResult.setTestCount(2);
        when(judgeEngine.runSample(any(SampleRunRequest.class))).thenReturn(runResult);

        TestCodeDTO request = new TestCodeDTO();
        request.setCode("int main(){}");
        request.setOption("cpp");
        request.setProblemId("10");
        request.setInputExample("1 2");
        request.setOutputExample("3");

        JudgeResultVO result = service.testSubmission(request, 7L);

        assertThat(result.getStatus()).isEqualTo("答案正确");
        ArgumentCaptor<SampleRunRequest> captor = ArgumentCaptor.forClass(SampleRunRequest.class);
        verify(judgeEngine).runSample(captor.capture());
        assertThat(captor.getValue().getTimeLimit()).isEqualTo(1500L);
        assertThat(captor.getValue().getMemoryLimit()).isEqualTo(512L);
    }

    @Test
    void testRejectsMissingProblem() {
        when(problemService.getProblemLimits(10L)).thenReturn(null);
        TestCodeDTO request = new TestCodeDTO();
        request.setProblemId("10");

        assertThatThrownBy(() -> service.testSubmission(request, 7L))
                .isInstanceOf(BusinessException.class);
        verify(judgeEngine, never()).runSample(any());
    }

    private SubmitCodeDTO submit(String problemId, String competitionId) {
        SubmitCodeDTO dto = new SubmitCodeDTO();
        dto.setCode("code");
        dto.setOption("cpp");
        dto.setProblemId(problemId);
        dto.setCompetitionId(competitionId);
        return dto;
    }

    private Problem problem(Long id, String title, int timeLimit, int memoryLimit) {
        return Problem.builder()
                .id(id)
                .title(title)
                .timeLimit(timeLimit)
                .memoryLimit(memoryLimit)
                .build();
    }

    private CompetitionVo individualCompetition() {
        CompetitionVo vo = new CompetitionVo();
        vo.setId(3L);
        vo.setParticipantType("INDIVIDUAL");
        vo.setNeedPassword(false);
        return vo;
    }
}
