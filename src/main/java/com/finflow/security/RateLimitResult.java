package com.finflow.security;

public record RateLimitResult(
    boolean isAllowed,
    int retryAfterSeconds
) {}
