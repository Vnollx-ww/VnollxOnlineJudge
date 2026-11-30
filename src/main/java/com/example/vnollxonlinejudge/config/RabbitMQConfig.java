package com.example.vnollxonlinejudge.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitMQConfig {

    @Value("${spring.rabbitmq.template.reply-timeout:10000}")
    private int replyTimeout;
    @Value("${spring.rabbitmq.listener.simple.concurrency:1}")
    private int concurrentConsumers;
    @Value("${spring.rabbitmq.listener.simple.max-concurrency:1}")
    private int maxConcurrentConsumers;
    @Value("${spring.rabbitmq.listener.simple.prefetch:1}")
    private int prefetchCount;

    // 队列定义
    @Bean
    public Queue judgeQueue() {
        Map<String, Object> queueArgs = new HashMap<>();
        queueArgs.put("x-max-priority", 10);
        return new Queue("submissionQueue", true, false, false, queueArgs);
    }

    @Bean
    public Queue notificationQueue() {
        return new Queue("notificationQueue", true);
    }

    @Bean
    public Queue replyQueue() {
        return new Queue("replyQueue", true);
    }

    /** 评测消息重试耗尽后的死信队列，保留原始消息和异常堆栈，便于人工排查/重放。 */
    @Bean
    public Queue judgeDeadLetterQueue() {
        return new Queue("judge.dlq", true);
    }

    @Bean
    public DirectExchange judgeDeadLetterExchange() {
        return new DirectExchange("judge.dlx");
    }

    @Bean
    public Binding judgeDeadLetterBinding() {
        return BindingBuilder.bind(judgeDeadLetterQueue())
                .to(judgeDeadLetterExchange())
                .with("judge.dead");
    }

    // 交换器定义
    @Bean
    public DirectExchange judgeExchange() {
        return new DirectExchange("judge");
    }

    @Bean
    public DirectExchange notificationExchange() {
        return new DirectExchange("notification");
    }

    // 绑定
    @Bean
    public Binding judgeBinding() {
        return BindingBuilder.bind(judgeQueue())
                .to(judgeExchange())
                .with("judge.submit");
    }

    @Bean
    public Binding notificationBinding() {
        return BindingBuilder.bind(notificationQueue())
                .to(notificationExchange())
                .with("notification.send");
    }

    // 只需要配置自定义的部分
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        template.setReplyTimeout(replyTimeout);
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        return buildListenerContainerFactory(connectionFactory);
    }

    /**
     * 评测队列专用：
     * <ul>
     *   <li>数据库等瞬时异常由 RetryInterceptor 有限重试 3 次；</li>
     *   <li>重试耗尽后 RepublishMessageRecoverer 把消息转投死信队列，避免静默丢失；</li>
     *   <li>默认不 requeue，避免永久性毒消息无限阻塞评测队列。</li>
     * </ul>
     * 通知队列仍使用默认工厂，保持原有重试行为。
     */
    @Bean("judgeListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory judgeListenerContainerFactory(
            ConnectionFactory connectionFactory, RabbitTemplate rabbitTemplate) {
        SimpleRabbitListenerContainerFactory factory = buildListenerContainerFactory(connectionFactory);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(1000, 2.0, 10000)
                .recoverer(new RepublishMessageRecoverer(rabbitTemplate, "judge.dlx", "judge.dead"))
                .build());
        return factory;
    }

    private SimpleRabbitListenerContainerFactory buildListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        factory.setConcurrentConsumers(concurrentConsumers);
        factory.setMaxConcurrentConsumers(maxConcurrentConsumers);
        factory.setPrefetchCount(prefetchCount);
        return factory;
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}