package com.finflow.messaging;

import com.finflow.config.RabbitMQConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);
    private final RabbitTemplate rabbitTemplate;

    public EventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    private void injectTraceHeaders(MessageProperties properties) {
        String traceId = MDC.get("traceId");
        if (traceId != null) {
            properties.setHeader("traceId", traceId);
        }
        String correlationId = MDC.get("correlationId");
        if (correlationId != null) {
            properties.setHeader("correlationId", correlationId);
        }
        String merchantId = MDC.get("merchantId");
        if (merchantId != null) {
            properties.setHeader("merchantId", merchantId);
        }
    }

    public void publishPaymentCreated(String paymentId) {
        log.info("Publishing payment.created event for paymentId: {}", paymentId);
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.PAYMENT_EXCHANGE,
            RabbitMQConfig.PAYMENT_CREATED_ROUTING_KEY,
            Map.of("paymentId", paymentId),
            message -> {
                injectTraceHeaders(message.getMessageProperties());
                return message;
            }
        );
    }

    public void publishPaymentRetry(String paymentId, int delayMs, int retryCount) {
        log.info("Publishing payment.retry event for paymentId: {}, delay: {}ms, retry: {}", paymentId, delayMs, retryCount);
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.PAYMENT_RETRY_EXCHANGE,
            RabbitMQConfig.PAYMENT_RETRY_ROUTING_KEY,
            Map.of("paymentId", paymentId),
            message -> {
                injectTraceHeaders(message.getMessageProperties());
                message.getMessageProperties().setExpiration(String.valueOf(delayMs));
                message.getMessageProperties().setHeader("retryCount", retryCount);
                return message;
            }
        );
    }

    public void publishPaymentDlx(String paymentId) {
        log.info("Publishing payment to DLX for paymentId: {}", paymentId);
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.PAYMENT_DLX,
            RabbitMQConfig.PAYMENT_DLQ_ROUTING_KEY,
            Map.of("paymentId", paymentId),
            message -> {
                injectTraceHeaders(message.getMessageProperties());
                return message;
            }
        );
    }

    public void publishWebhookDelivery(String deliveryId) {
        log.info("Publishing webhook.delivery event for deliveryId: {}", deliveryId);
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.WEBHOOK_EXCHANGE,
            RabbitMQConfig.WEBHOOK_DELIVERY_ROUTING_KEY,
            Map.of("deliveryId", deliveryId),
            message -> {
                injectTraceHeaders(message.getMessageProperties());
                return message;
            }
        );
    }

    public void publishWebhookRetry(String deliveryId, int delayMs) {
        log.info("Publishing webhook.retry event for deliveryId: {}, delay: {}ms", deliveryId, delayMs);
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.WEBHOOK_RETRY_EXCHANGE,
            RabbitMQConfig.WEBHOOK_RETRY_ROUTING_KEY,
            Map.of("deliveryId", deliveryId),
            message -> {
                injectTraceHeaders(message.getMessageProperties());
                message.getMessageProperties().setExpiration(String.valueOf(delayMs));
                return message;
            }
        );
    }
}
