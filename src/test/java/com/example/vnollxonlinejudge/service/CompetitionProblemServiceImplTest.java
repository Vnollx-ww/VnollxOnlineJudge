package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.mapper.CompetitionProblemMapper;
import com.example.vnollxonlinejudge.model.entity.Competition;
import com.example.vnollxonlinejudge.service.serviceImpl.CompetitionProblemServiceImpl;
import com.example.vnollxonlinejudge.utils.DateTimeUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionProblemServiceImplTest {

    @Mock private ProblemService problemService;
    @Mock private CompetitionAccessService competitionAccessService;
    @Mock private CompetitionProblemMapper competitionProblemMapper;

    private CompetitionProblemServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CompetitionProblemServiceImpl(problemService, competitionAccessService);
        ReflectionTestUtils.setField(service, "baseMapper", competitionProblemMapper);
    }

    @Test
    void problemNotUsedByCompetitionIsVisible() {
        when(competitionProblemMapper.selectCompetitionsByProblemId(10L)).thenReturn(java.util.List.of());
        assertThatCode(() -> service.assertProblemVisible(10L, 7L)).doesNotThrowAnyException();
    }

    @Test
    void problemInEndedCompetitionIsVisible() {
        when(competitionProblemMapper.selectCompetitionsByProblemId(10L))
                .thenReturn(java.util.List.of(competition(-3, -1, false)));

        assertThatCode(() -> service.assertProblemVisible(10L, 7L)).doesNotThrowAnyException();
    }

    @Test
    void problemInUpcomingCompetitionIsHidden() {
        when(competitionProblemMapper.selectCompetitionsByProblemId(10L))
                .thenReturn(java.util.List.of(competition(1, 3, false)));

        assertThatThrownBy(() -> service.assertProblemVisible(10L, 7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("尚未开放");
    }

    @Test
    void runningPasswordCompetitionRequiresAccess() {
        when(competitionProblemMapper.selectCompetitionsByProblemId(10L))
                .thenReturn(java.util.List.of(competition(-1, 1, true)));
        when(competitionAccessService.hasAccess(any(Competition.class), any())).thenReturn(false);

        assertThatThrownBy(() -> service.assertProblemVisible(10L, 7L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void runningPasswordCompetitionIsVisibleAfterVerification() {
        when(competitionProblemMapper.selectCompetitionsByProblemId(10L))
                .thenReturn(java.util.List.of(competition(-1, 1, true)));
        when(competitionAccessService.hasAccess(any(Competition.class), any())).thenReturn(true);

        assertThatCode(() -> service.assertProblemVisible(10L, 7L)).doesNotThrowAnyException();
    }

    @Test
    void existsUsesDatabaseCheck() {
        when(competitionProblemMapper.selectCount(any())).thenReturn(1L);
        org.assertj.core.api.Assertions.assertThat(service.exists(1L, 10L)).isTrue();
    }

    private Competition competition(int beginOffsetHours, int endOffsetHours, boolean needPassword) {
        LocalDateTime now = LocalDateTime.now(DateTimeUtils.BEIJING_ZONE);
        return Competition.builder()
                .id(1L)
                .needPassword(needPassword)
                .password(needPassword ? "p" : null)
                .beginTime(DateTimeUtils.format(now.plusHours(beginOffsetHours)))
                .endTime(DateTimeUtils.format(now.plusHours(endOffsetHours)))
                .participantType("INDIVIDUAL")
                .build();
    }
}
