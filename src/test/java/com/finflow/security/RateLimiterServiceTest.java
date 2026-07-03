package com.finflow.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RateLimiterServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private com.finflow.common.MetricsService metricsService;

    private RateLimiterService rateLimiterService;

    @BeforeEach
    public void setUp() {
        rateLimiterService = new RateLimiterService(redisTemplate, metricsService);
    }

    @Test
    public void testIsAllowed_UnderLimit() {
        when(redisTemplate.execute(
            any(RedisScript.class),
            eq(Collections.singletonList("ratelimit:merchant-1")),
            anyString(),
            anyString(),
            anyString(),
            anyString()
        )).thenReturn(-1L);

        boolean allowed = rateLimiterService.isAllowed("merchant-1", 100, 60000);

        assertThat(allowed).isTrue();
    }

    @Test
    public void testIsAllowed_OverLimit() {
        when(redisTemplate.execute(
            any(RedisScript.class),
            eq(Collections.singletonList("ratelimit:merchant-1")),
            anyString(),
            anyString(),
            anyString(),
            anyString()
        )).thenReturn(System.currentTimeMillis() - 10000);

        boolean allowed = rateLimiterService.isAllowed("merchant-1", 100, 60000);

        assertThat(allowed).isFalse();
    }

    @Test
    public void testIsAllowed_RedisError_Fallback() {
        when(redisTemplate.execute(
            any(RedisScript.class),
            eq(Collections.singletonList("ratelimit:merchant-1")),
            anyString(),
            anyString(),
            anyString(),
            anyString()
        )).thenThrow(new RuntimeException("Redis connection error"));

        boolean allowed = rateLimiterService.isAllowed("merchant-1", 100, 60000);

        // Should return true (fail-open strategy)
        assertThat(allowed).isTrue();
    }
}
