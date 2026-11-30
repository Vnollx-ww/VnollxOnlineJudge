package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.mapper.PracticeProblemMapper;
import com.example.vnollxonlinejudge.model.entity.PracticeProblem;
import com.example.vnollxonlinejudge.model.vo.problem.ProblemBasicVo;
import com.example.vnollxonlinejudge.service.serviceImpl.PracticeProblemServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PracticeProblemServiceImplTest {

    @Mock private ProblemService problemService;
    @Mock private PracticeProblemMapper practiceProblemMapper;

    private PracticeProblemServiceImpl service;

    @BeforeEach
    void setUp() {
        service = spy(new PracticeProblemServiceImpl(problemService));
        ReflectionTestUtils.setField(service, "baseMapper", practiceProblemMapper);
    }

    @Test
    void batchQueryReturnsEmptyWithoutDatabaseCall() {
        assertThat(service.getProblemListByPracticeIds(List.of())).isEmpty();
        verifyNoInteractions(practiceProblemMapper);
    }

    @Test
    void addProblemsFiltersDuplicatesAndExistingRows() {
        when(problemService.getProblemBasicMap(any())).thenReturn(Map.of(
                10L, new ProblemBasicVo(10L, "A", "easy"),
                11L, new ProblemBasicVo(11L, "B", "easy")));
        when(practiceProblemMapper.selectList(any())).thenReturn(List.of(
                PracticeProblem.builder().practiceId(1L).problemId(10L).build()));
        when(practiceProblemMapper.selectCount(any())).thenReturn(2L);
        doReturn(true).when(service).saveBatch(any());

        service.addProblems(1L, List.of(10L, 11L, 11L));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<PracticeProblem>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(service).saveBatch(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        PracticeProblem saved = captor.getValue().iterator().next();
        assertThat(saved.getProblemId()).isEqualTo(11L);
        assertThat(saved.getProblemOrder()).isEqualTo(3);
    }
}
