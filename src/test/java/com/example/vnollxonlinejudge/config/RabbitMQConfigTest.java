package com.example.vnollxonlinejudge.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RabbitMQConfigTest {

    @Test
    void judgeListenerFactoryHasFiniteRetryAdvice() {
        RabbitMQConfig config = new RabbitMQConfig();
        SimpleRabbitListenerContainerFactory factory = config.judgeListenerContainerFactory(
                mock(ConnectionFactory.class), mock(RabbitTemplate.class));

        assertThat(factory.getAdviceChain()).isNotEmpty();
    }

    @Test
    void deadLetterQueueAndExchangeAreDeclared() {
        RabbitMQConfig config = new RabbitMQConfig();

        assertThat(config.judgeDeadLetterQueue().getName()).isEqualTo("judge.dlq");
        assertThat(config.judgeDeadLetterExchange().getName()).isEqualTo("judge.dlx");
        assertThat(config.judgeDeadLetterBinding().getRoutingKey()).isEqualTo("judge.dead");
    }
}
