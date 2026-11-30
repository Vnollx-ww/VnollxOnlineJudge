package com.example.vnollxonlinejudge.controller;

import com.example.vnollxonlinejudge.model.query.SubmissionQuery;
import com.example.vnollxonlinejudge.model.vo.submission.SubmissionVo;
import com.example.vnollxonlinejudge.service.CompetitionAccessService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubmissionControllerTest {

    @Mock private SubmissionService submissionService;
    @Mock private CompetitionAccessService competitionAccessService;
    private SubmissionController controller;

    @BeforeEach
    void setUp() {
        controller = new SubmissionController(submissionService, competitionAccessService);
        UserContextHolder.setCurrentUserId(7L);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void detailPassesCurrentUserForOwnershipCheck() {
        SubmissionVo vo = new SubmissionVo();
        when(submissionService.getSubmissionById(5L, 7L)).thenReturn(vo);

        assertThat(controller.getSubmissionById("5").getData()).isSameAs(vo);
    }

    @Test
    void listPassesCurrentUserForAccessCheck() {
        SubmissionQuery query = new SubmissionQuery();
        when(submissionService.getSubmissionList(query, 7L)).thenReturn(List.of());

        assertThat(controller.getSubmissionList(query).getData()).isEmpty();
        verify(submissionService).getSubmissionList(query, 7L);
    }

    @Test
    void countPassesCurrentUserForAccessCheck() {
        SubmissionQuery query = new SubmissionQuery();
        when(submissionService.getCount(query, 7L)).thenReturn(3L);

        assertThat(controller.getSubmissionCount(query).getData()).isEqualTo(3L);
    }
}
