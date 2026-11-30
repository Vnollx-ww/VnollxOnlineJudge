package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.exception.BusinessException;
import com.example.vnollxonlinejudge.filter.BloomFilter;
import com.example.vnollxonlinejudge.model.result.Result;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemVo;
import com.example.vnollxonlinejudge.service.CompetitionProblemService;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProblemControllerTest {

    @Mock private ProblemService problemService;
    @Mock private CompetitionProblemService competitionProblemService;
    @Mock private BloomFilter bloomFilter;

    private ProblemController controller;

    @BeforeEach
    void setUp() {
        controller = new ProblemController(problemService, competitionProblemService, bloomFilter);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void openProblemChecksCompetitionVisibility() {
        ProblemVo vo = problem(10L, true);
        when(problemService.getProblemInfo(10L, 0L, null)).thenReturn(vo);

        Result<ProblemVo> result = controller.getProblemById("10", null);

        assertThat(result.getData()).isSameAs(vo);
        verify(competitionProblemService).assertProblemVisible(10L, null);
    }

    @Test
    void closedProblemIsRejectedForRegularUser() {
        when(problemService.getProblemInfo(10L, 0L, null)).thenReturn(problem(10L, false));

        assertThatThrownBy(() -> controller.getProblemById("10", null))
                .isInstanceOf(BusinessException.class);
        verify(competitionProblemService, never()).assertProblemVisible(anyLong(), any());
    }

    @Test
    void adminCanReadClosedProblemWithoutCompetitionCheck() {
        UserContextHolder.setCurrentUserIdentity("ADMIN");
        ProblemVo vo = problem(10L, false);
        when(problemService.getProblemInfo(10L, 0L, null)).thenReturn(vo);

        assertThat(controller.getProblemById("10", null).getData()).isSameAs(vo);
        verify(competitionProblemService, never()).assertProblemVisible(anyLong(), any());
    }

    @Test
    void missingIdAndNameIsRejected() {
        assertThatThrownBy(() -> controller.getProblemById(null, " "))
                .isInstanceOf(BusinessException.class);
        verify(problemService, never()).getProblemInfo(anyLong(), anyLong(), eq(null));
    }

    @Test
    void invalidIdIsRejected() {
        assertThatThrownBy(() -> controller.getProblemById("abc", null))
                .isInstanceOf(BusinessException.class);
    }

    private ProblemVo problem(Long id, boolean open) {
        ProblemVo vo = new ProblemVo();
        vo.setId(id);
        vo.setOpen(open);
        return vo;
    }
}
