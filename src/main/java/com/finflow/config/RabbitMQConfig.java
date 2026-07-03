package com.finflow.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitMQConfig {

    // Exchange Names
    public static final String PAYMENT_EXCHANGE = "payment.exchange";
    public static final String PAYMENT_RETRY_EXCHANGE = "payment.retry.exchange";
    public static final String PAYMENT_DLX = "payment.settlement.dlx";
    public static final String WEBHOOK_EXCHANGE = "webhook.exchange";
    public static final String WEBHOOK_RETRY_EXCHANGE = "webhook.retry.exchange";

    // Queue Names
    public static final String PAYMENT_CREATED_QUEUE = "payment.created.queue";
    public static final String PAYMENT_CREATED_RETRY_QUEUE = "payment.created.retry.queue";
    public static final String PAYMENT_DLQ = "payment.settlement.dlq";
    public static final String WEBHOOK_DELIVERY_QUEUE = "webhook.delivery.queue";
    public static final String WEBHOOK_RETRY_QUEUE = "webhook.retry.queue";

    // Routing Keys
    public static final String PAYMENT_CREATED_ROUTING_KEY = "payment.created";
    public static final String PAYMENT_RETRY_ROUTING_KEY = "payment.retry";
    public static final String PAYMENT_DLQ_ROUTING_KEY = "payment.settlement.dlq.routing";
    public static final String WEBHOOK_DELIVERY_ROUTING_KEY = "webhook.delivery";
    public static final String WEBHOOK_RETRY_ROUTING_KEY = "webhook.retry";

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jackson2JsonMessageConverter());
        return template;
    }

    @Bean
    public org.springframework.amqp.rabbit.core.RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new org.springframework.amqp.rabbit.core.RabbitAdmin(connectionFactory);
    }

    // --- PAYMENT QUEUE TOPOLOGY ---

    @Bean
    public TopicExchange paymentExchange() {
        return new TopicExchange(PAYMENT_EXCHANGE);
    }

    @Bean
    public TopicExchange paymentRetryExchange() {
        return new TopicExchange(PAYMENT_RETRY_EXCHANGE);
    }

    @Bean
    public TopicExchange paymentDlx() {
        return new TopicExchange(PAYMENT_DLX);
    }

    @Bean
    public Queue paymentCreatedQueue() {
        // Direct poison messages that fail basic validation or exceed retries to DLX
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", PAYMENT_DLX);
        args.put("x-dead-letter-routing-key", PAYMENT_DLQ_ROUTING_KEY);
        return new Queue(PAYMENT_CREATED_QUEUE, true, false, false, args);
    }

    @Bean
    public Queue paymentCreatedRetryQueue() {
        // Expired messages are routed back to main payment exchange
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", PAYMENT_EXCHANGE);
        args.put("x-dead-letter-routing-key", PAYMENT_CREATED_ROUTING_KEY);
        return new Queue(PAYMENT_CREATED_RETRY_QUEUE, true, false, false, args);
    }

    @Bean
    public Queue paymentDlq() {
        return new Queue(PAYMENT_DLQ, true, false, false);
    }

    @Bean
    public Binding paymentCreatedBinding() {
        return BindingBuilder.bind(paymentCreatedQueue())
                .to(paymentExchange())
                .with(PAYMENT_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding paymentRetryBinding() {
        return BindingBuilder.bind(paymentCreatedRetryQueue())
                .to(paymentRetryExchange())
                .with(PAYMENT_RETRY_ROUTING_KEY);
    }

    @Bean
    public Binding paymentDlqBinding() {
        return BindingBuilder.bind(paymentDlq())
                .to(paymentDlx())
                .with(PAYMENT_DLQ_ROUTING_KEY);
    }

    // --- WEBHOOK QUEUE TOPOLOGY ---

    @Bean
    public TopicExchange webhookExchange() {
        return new TopicExchange(WEBHOOK_EXCHANGE);
    }

    @Bean
    public TopicExchange webhookRetryExchange() {
        return new TopicExchange(WEBHOOK_RETRY_EXCHANGE);
    }

    @Bean
    public Queue webhookDeliveryQueue() {
        return new Queue(WEBHOOK_DELIVERY_QUEUE, true, false, false);
    }

    @Bean
    public Queue webhookRetryQueue() {
        // Retry Queue redirects messages back to webhook exchange on expiration
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", WEBHOOK_EXCHANGE);
        args.put("x-dead-letter-routing-key", WEBHOOK_DELIVERY_ROUTING_KEY);
        return new Queue(WEBHOOK_RETRY_QUEUE, true, false, false, args);
    }

    @Bean
    public Binding webhookDeliveryBinding() {
        return BindingBuilder.bind(webhookDeliveryQueue())
                .to(webhookExchange())
                .with(WEBHOOK_DELIVERY_ROUTING_KEY);
    }

    @Bean
    public Binding webhookRetryBinding() {
        return BindingBuilder.bind(webhookRetryQueue())
                .to(webhookRetryExchange())
                .with(WEBHOOK_RETRY_ROUTING_KEY);
    }
}
