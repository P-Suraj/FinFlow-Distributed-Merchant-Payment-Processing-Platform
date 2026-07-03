package com.finflow.webhook;

import com.finflow.config.RabbitMQConfig;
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
public class WebhookDeliveryWorker {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryWorker.class);
    private final WebhookDeliveryService webhookDeliveryService;

    public WebhookDeliveryWorker(WebhookDeliveryService webhookDeliveryService) {
        this.webhookDeliveryService = webhookDeliveryService;
    }

    @RabbitListener(queues = RabbitMQConfig.WEBHOOK_DELIVERY_QUEUE)
    public void handleWebhookDelivery(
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

        String deliveryId = message.get("deliveryId");

        try {
            if (deliveryId == null) {
                log.error("Received webhook message with null deliveryId: {}", message);
                channel.basicReject(deliveryTag, false);
                return;
            }

            log.info("Webhook worker processing deliveryId: {}", deliveryId);
            webhookDeliveryService.deliverWebhook(deliveryId);
            
            // Acknowledge the message upon completion (successful or tracked failure)
            channel.basicAck(deliveryTag, false);
            log.info("Webhook worker ACKed deliveryId: {}", deliveryId);

        } catch (Exception e) {
            log.error("Error processing webhook delivery for deliveryId: {}, rejecting", deliveryId, e);
            channel.basicReject(deliveryTag, false);
        } finally {
            MDC.clear();
        }
    }
}
