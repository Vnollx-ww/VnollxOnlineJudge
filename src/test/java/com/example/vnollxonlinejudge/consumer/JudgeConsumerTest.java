package com.example.vnollxonlinejudge.consumer;

import com.example.vnollxonlinejudge.judge.engine.JudgeEngine;
import com.example.vnollxonlinejudge.model.entity.JudgeInfo;
import com.example.vnollxonlinejudge.service.ProblemService;
import com.example.vnollxonlinejudge.service.SubmissionService;
import com.example.vnollxonlinejudge.websocket.JudgeWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JudgeConsumerTest {

    @Mock private SubmissionService submissionService;
    @Mock private JudgeEngine judgeEngine;
    @Mock private JudgeWebSocketHandler judgeWebSocketHandler;
    @Mock private ProblemService problemService;

    private JudgeConsumer consumer;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        consumer = new JudgeConsumer(objectMapper, submissionService, judgeEngine,
                judgeWebSocketHandler, problemService);
    }

    @Test
    void databaseFailureIsRethrownForRetryAndDeadLetter() throws Exception {
        JudgeInfo info = judgeInfo();
        MessageProperties properties = new MessageProperties();
        properties.setRedelivered(false);
        Message message = new Message(objectMapper.writeValueAsBytes(info), properties);
        when(submissionService.tryMarkJudging(anyLong(), anyBoolean()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> consumer.handleSubmission(message))
                .isInstanceOf(DataAccessResourceFailureException.class);
        verify(submissionService, never()).markJudgeErrorIfPending(anyLong(), anyString());
    }

    @Test
    void judgeErrorIsNotPushedWhenSubmissionAlreadyHasFinalResult() {
        JudgeInfo info = judgeInfo();
        when(submissionService.markJudgeErrorIfPending(anyLong(), anyString())).thenReturn(false);

        assertThatCode(() -> ReflectionTestUtils.invokeMethod(consumer, "markJudgeError", info))
                .doesNotThrowAnyException();
        verify(judgeWebSocketHandler, never()).sendMessageToUser(anyLong(), anyString());
    }

    @Test
    void judgeErrorIsPushedWhenSubmissionWasStillPending() {
        JudgeInfo info = judgeInfo();
        when(submissionService.markJudgeErrorIfPending(anyLong(), anyString())).thenReturn(true);

        ReflectionTestUtils.invokeMethod(consumer, "markJudgeError", info);

        verify(judgeWebSocketHandler).sendMessageToUser(anyLong(), anyString());
    }

    private JudgeInfo judgeInfo() {
        return JudgeInfo.builder()
                .snowflakeId(1L)
                .userId(7L)
                .problemId(10L)
                .competitionId(0L)
                .code("code")
                .language("cpp")
                .time(1000L)
                .memory(256L)
                .build();
    }
}
