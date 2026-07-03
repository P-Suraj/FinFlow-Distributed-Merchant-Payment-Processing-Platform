package com.finflow.webhook.dto;

import com.finflow.webhook.entity.WebhookEndpoint;

public record WebhookEndpointResponse(
    String id,
    String url,
    String secret,
    boolean active
) {
    public static WebhookEndpointResponse from(WebhookEndpoint endpoint) {
        return new WebhookEndpointResponse(
            endpoint.getId(),
            endpoint.getUrl(),
            endpoint.getSecret(),
            endpoint.isActive()
        );
    }
}
