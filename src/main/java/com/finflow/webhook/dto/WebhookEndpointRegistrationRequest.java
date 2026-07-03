package com.finflow.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record WebhookEndpointRegistrationRequest(
    @NotBlank(message = "url is required")
    @Size(max = 500, message = "url length must be 500 characters or less")
    String url
) {}
