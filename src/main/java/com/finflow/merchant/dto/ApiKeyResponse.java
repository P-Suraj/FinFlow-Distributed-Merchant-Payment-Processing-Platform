package com.finflow.merchant.dto;

import java.time.Instant;

public record ApiKeyResponse(
    String id,
    String name,
    String prefix,
    String apiKey,
    boolean active,
    Instant createdAt
) {}
