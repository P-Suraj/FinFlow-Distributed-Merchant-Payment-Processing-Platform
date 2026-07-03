package com.finflow.settlement;

import com.finflow.config.RabbitMQConfig;
import com.finflow.messaging.EventPublisher;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Headers;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

@Component
public class SettlementWorker {

    private static final Logger log = LoggerFactory.getLogger(SettlementWorker.class);
    private static final int MAX_RETRIES = 3;

    private final SettlementService settlementService;
    private final EventPublisher eventPublisher;

    public SettlementWorker(SettlementService settlementService, EventPublisher eventPublisher) {
        this.settlementService = settlementService;
        this.eventPublisher = eventPublisher;
    }

    @RabbitListener(queues = RabbitMQConfig.PAYMENT_CREATED_QUEUE)
    public void handlePaymentCreated(
            Map<String, String> message,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag,
            @Headers Map<String, Object> headers) throws IOException {

        // Propagate tracing from headers into MDC
        String traceId = (String) headers.get("traceId");
        String correlationId = (String) headers.get("correlationId");
        String merchantId = (String) headers.get("merchantId");

        if (traceId != null) MDC.put("traceId", traceId);
        if (correlationId != null) MDC.put("correlationId", correlationId);
        if (merchantId != null) MDC.put("merchantId", merchantId);

        String paymentId = message.get("paymentId");
        if (paymentId != null) {
            MDC.put("paymentId", paymentId);
        }

        // Determine current retry count
        Integer retryCount = 0;
        Object retryHeader = headers.get("retryCount");
        if (retryHeader instanceof Number) {
            retryCount = ((Number) retryHeader).intValue();
        }

        try {
            if (paymentId == null) {
                log.error("Received payment created message with null paymentId: {}", message);
                channel.basicReject(deliveryTag, false); // Send directly to DLQ
                return;
            }

            log.info("Settlement worker processing paymentId: {} (Attempt: {})", paymentId, retryCount + 1);
            settlementService.processSettlement(paymentId);
            
            // Acknowledge receipt only after successful commit of all DB states
            channel.basicAck(deliveryTag, false);
            log.info("Settlement worker ACKed paymentId: {}", paymentId);
            
        } catch (Exception e) {
            log.error("Error processing settlement for paymentId: {} (Attempt: {})", paymentId, retryCount + 1, e);
            
            if (retryCount < MAX_RETRIES) {
                int nextRetryCount = retryCount + 1;
                int delayMs = (int) Math.pow(2, nextRetryCount) * 1000;
                
                log.info("Scheduling settlement retry for paymentId: {} in {}ms (Retry attempt: {})", 
                    paymentId, delayMs, nextRetryCount);
                
                // Republish to retry exchange
                eventPublisher.publishPaymentRetry(paymentId, delayMs, nextRetryCount);
                
                // Acknowledge old message so it doesn't stay in queue
                channel.basicAck(deliveryTag, false);
            } else {
                log.error("Max retries ({}) exhausted for paymentId: {}. Sending to DLQ.", MAX_RETRIES, paymentId);
                // Publish to DLX and ACK the message
                eventPublisher.publishPaymentDlx(paymentId);
                channel.basicAck(deliveryTag, false);
            }
        } finally {
            MDC.clear();
        }
    }
}
