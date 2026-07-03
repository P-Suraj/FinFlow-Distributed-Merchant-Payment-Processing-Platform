package com.finflow.security;

import com.finflow.common.MetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

@Service
public class RateLimiterService {

    private static final Logger log = LoggerFactory.getLogger(RateLimiterService.class);
    
    private final RedisTemplate<String, String> redisTemplate;
    private final RedisScript<Long> rateLimitScript;
    private final MetricsService metricsService;

    public RateLimiterService(RedisTemplate<String, String> redisTemplate, MetricsService metricsService) {
        this.redisTemplate = redisTemplate;
        this.metricsService = metricsService;
        
        // Hardened Lua script to calculate dynamic Retry-After.
        // Returns -1 if allowed, or the score (timestamp) of the oldest request in the window if blocked.
        String scriptSource = 
            "local key = KEYS[1]\n" +
            "local now = tonumber(ARGV[1])\n" +
            "local window = tonumber(ARGV[2])\n" +
            "local limit = tonumber(ARGV[3])\n" +
            "local member = ARGV[4]\n" +
            "\n" +
            "redis.call('zremrangebyscore', key, 0, now - window)\n" +
            "local current_requests = redis.call('zcard', key)\n" +
            "if current_requests < limit then\n" +
            "    redis.call('zadd', key, now, member)\n" +
            "    redis.call('expire', key, math.ceil(window / 1000))\n" +
            "    return -1\n" +
            "else\n" +
            "    local oldest = redis.call('zrange', key, 0, 0, 'WITHSCORES')\n" +
            "    if oldest and oldest[2] then\n" +
            "        return tonumber(oldest[2])\n" +
            "    else\n" +
            "        return now\n" +
            "    end\n" +
            "end";
        
        this.rateLimitScript = new DefaultRedisScript<>(scriptSource, Long.class);
    }

    public RateLimitResult checkLimit(String merchantId, int limit, long windowMs) {
        String key = "ratelimit:" + merchantId;
        long now = System.currentTimeMillis();
        String member = now + "-" + UUID.randomUUID();

        try {
            Long result = redisTemplate.execute(
                rateLimitScript,
                Collections.singletonList(key),
                String.valueOf(now),
                String.valueOf(windowMs),
                String.valueOf(limit),
                member
            );
            
            if (result == null || result == -1L) {
                return new RateLimitResult(true, 0);
            }
            
            // Blocked. Record metrics.
            metricsService.incrementRateLimitHits();
            
            long oldestTimestamp = result;
            long waitTimeMs = (oldestTimestamp + windowMs) - now;
            int retryAfterSeconds = (int) Math.max(1, Math.ceil(waitTimeMs / 1000.0));
            
            return new RateLimitResult(false, retryAfterSeconds);
        } catch (Exception e) {
            log.error("Redis connection error during rate limiting check, bypassing limit for merchant: {}", merchantId, e);
            return new RateLimitResult(true, 0);
        }
    }

    public boolean isAllowed(String merchantId, int limit, long windowMs) {
        return checkLimit(merchantId, limit, windowMs).isAllowed();
    }
}
