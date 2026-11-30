package com.example.vnollxonlinejudge.consumer;

import com.example.vnollxonlinejudge.model.entity.Notification;
import com.example.vnollxonlinejudge.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    @Mock
    private NotificationService notificationService;

    private NotificationConsumer consumer;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        consumer = new NotificationConsumer(objectMapper, notificationService);
    }

    @Test
    void malformedMessageIsAckedAndNotRethrown() {
        Message message = MessageBuilder.withBody("not-json".getBytes()).build();

        assertThatCode(() -> consumer.handleSubmission(message)).doesNotThrowAnyException();
        verifyNoInteractions(notificationService);
    }

    @Test
    void validMessageIsDelegatedToService() throws Exception {
        Notification notification = Notification.builder()
                .title("t")
                .description("d")
                .userId(7L)
                .build();
        Message message = MessageBuilder.withBody(objectMapper.writeValueAsBytes(notification)).build();

        consumer.handleSubmission(message);

        verify(notificationService).sendNotification(any(Notification.class), eq(0L));
    }
}
