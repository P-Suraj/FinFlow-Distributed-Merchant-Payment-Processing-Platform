package com.finflow.merchant.dto;

import java.time.Instant;

public record ApiKeyMetadata(
    String id,
    String name,
    String prefix,
    boolean active,
    Instant createdAt,
    Instant expiresAt
) {}
