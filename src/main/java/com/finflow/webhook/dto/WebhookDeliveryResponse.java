package com.finflow.webhook.dto;

import com.finflow.webhook.entity.WebhookDelivery;
import java.time.Instant;

public record WebhookDeliveryResponse(
    String id,
    String endpointUrl,
    String eventType,
    String status,
    int attemptCount,
    Instant lastAttemptAt,
    Integer responseCode,
    String responseBody,
    Instant createdAt
) {
    public static WebhookDeliveryResponse from(WebhookDelivery delivery) {
        return new WebhookDeliveryResponse(
            delivery.getId(),
            delivery.getEndpoint().getUrl(),
            delivery.getEventType(),
            delivery.getStatus().name(),
            delivery.getAttemptCount(),
            delivery.getLastAttemptAt(),
            delivery.getResponseCode(),
            delivery.getResponseBody(),
            delivery.getCreatedAt()
        );
    }
}
