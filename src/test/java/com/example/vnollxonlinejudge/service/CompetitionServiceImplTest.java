package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionMapper;
import com.example.vnollxonlinejudge.mapper.CompetitionTeamMapper;
import com.example.vnollxonlinejudge.mapper.CompetitionTeamMemberMapper;
import com.example.vnollxonlinejudge.mapper.ProblemMapper;
import com.example.vnollxonlinejudge.mapper.SubmissionMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.service.serviceImpl.CompetitionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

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

    private CompetitionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompetitionServiceImpl(competitionUserService, competitionProblemService,
                userSolvedProblemService, submissionService, submissionMapper, problemMapper,
                competitionTeamMapper, competitionTeamMemberMapper, competitionTeamService, userService);
        ReflectionTestUtils.setField(service, "baseMapper", competitionMapper);
    }

    @Test
    void createRequiresPasswordWhenProtectionEnabled() {
        assertThatThrownBy(() -> service.createCompetition(
                "t", "d", "2026-01-01 00:00:00", "2026-01-02 00:00:00", "", true, "INDIVIDUAL"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createStoresPasswordOnlyWhenEnabled() {
        when(competitionMapper.insert(any(Competition.class))).thenReturn(1);

        service.createCompetition("t", "d", "2026-01-01 00:00:00", "2026-01-02 00:00:00",
                "secret", true, "TEAM");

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
                "secret", false, null);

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
                "2026-01-02 00:00:00", "", true, "INDIVIDUAL");

        assertThat(existing.getPassword()).isEqualTo("old");
        verify(competitionMapper).updateById(existing);
    }

    @Test
    void updateRejectsBlankPasswordWhenNoExistingPassword() {
        when(competitionMapper.selectById(1L)).thenReturn(competition(null));

        assertThatThrownBy(() -> service.updateCompetition(1L, "t2", "d2",
                "2026-01-01 00:00:00", "2026-01-02 00:00:00", "", true, "INDIVIDUAL"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void updateDisablingProtectionClearsPassword() {
        Competition existing = competition("old");
        when(competitionMapper.selectById(1L)).thenReturn(existing);
        when(competitionMapper.updateById(any(Competition.class))).thenReturn(1);

        service.updateCompetition(1L, "t2", "d2", "2026-01-01 00:00:00",
                "2026-01-02 00:00:00", "ignored", false, "INDIVIDUAL");

        assertThat(existing.getPassword()).isNull();
        assertThat(existing.getNeedPassword()).isFalse();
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
}
