package com.finflow.payment;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private final RedisTemplate<String, String> redisTemplate;
    
    private final RedisScript<Long> releaseScript;
    private final RedisScript<Long> updateScript;

    public IdempotencyService(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;

        // Lua script to atomically release lock if ownership token matches
        String releaseScriptSource =
            "if redis.call('get', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('del', KEYS[1])\n" +
            "else\n" +
            "    return 0\n" +
            "end";
        this.releaseScript = new DefaultRedisScript<>(releaseScriptSource, Long.class);

        // Lua script to atomically update lock status to completed paymentId if ownership token matches
        String updateScriptSource =
            "if redis.call('get', KEYS[1]) == ARGV[1] then\n" +
            "    redis.call('set', KEYS[1], ARGV[2])\n" +
            "    redis.call('expire', KEYS[1], tonumber(ARGV[3]))\n" +
            "    return 1\n" +
            "else\n" +
            "    return 0\n" +
            "end";
        this.updateScript = new DefaultRedisScript<>(updateScriptSource, Long.class);
    }

    private String buildRedisKey(String merchantId, String idempotencyKey) {
        return "idempotency:" + merchantId + ":" + idempotencyKey;
    }

    public IdempotencyResult acquireLock(String merchantId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return IdempotencyResult.newRequest(null);
        }

        String key = buildRedisKey(merchantId, idempotencyKey);
        String token = UUID.randomUUID().toString();
        String lockValue = "IN_PROGRESS:" + token;

        try {
            // SET key IN_PROGRESS:<token> NX EX 300
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, lockValue, Duration.ofMinutes(5));
            if (Boolean.TRUE.equals(success)) {
                return IdempotencyResult.newRequest(token);
            }

            // Key already exists, retrieve value to inspect
            String value = redisTemplate.opsForValue().get(key);
            if (value != null && value.startsWith("IN_PROGRESS:")) {
                return IdempotencyResult.inProgress();
            }

            // Processed successfully, value is the payment ID
            return IdempotencyResult.duplicateCompleted(value);
        } catch (Exception e) {
            log.error("Redis connection error during idempotency check, falling back to database constraints", e);
            return IdempotencyResult.fallback();
        }
    }

    public void updateLock(String merchantId, String idempotencyKey, String paymentId, String token) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || token == null) {
            return;
        }

        String key = buildRedisKey(merchantId, idempotencyKey);
        String expectedValue = "IN_PROGRESS:" + token;
        long expirySeconds = Duration.ofHours(24).toSeconds();

        try {
            redisTemplate.execute(
                updateScript,
                Collections.singletonList(key),
                expectedValue,
                paymentId,
                String.valueOf(expirySeconds)
            );
        } catch (Exception e) {
            log.error("Failed to update idempotency key with ownership token in Redis", e);
        }
    }

    public void releaseLock(String merchantId, String idempotencyKey, String token) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || token == null) {
            return;
        }

        String key = buildRedisKey(merchantId, idempotencyKey);
        String expectedValue = "IN_PROGRESS:" + token;

        try {
            redisTemplate.execute(
                releaseScript,
                Collections.singletonList(key),
                expectedValue
            );
        } catch (Exception e) {
            log.error("Failed to release idempotency key with ownership token in Redis", e);
        }
    }

    public static class IdempotencyResult {
        private final boolean newRequest;
        private final boolean inProgress;
        private final boolean fallback;
        private final String paymentId;
        private final String token;

        private IdempotencyResult(boolean newRequest, boolean inProgress, boolean fallback, String paymentId, String token) {
            this.newRequest = newRequest;
            this.inProgress = inProgress;
            this.fallback = fallback;
            this.paymentId = paymentId;
            this.token = token;
        }

        public static IdempotencyResult newRequest(String token) {
            return new IdempotencyResult(true, false, false, null, token);
        }

        public static IdempotencyResult inProgress() {
            return new IdempotencyResult(false, true, false, null, null);
        }

        public static IdempotencyResult fallback() {
            return new IdempotencyResult(true, false, true, null, null);
        }

        public static IdempotencyResult duplicateCompleted(String paymentId) {
            return new IdempotencyResult(false, false, false, paymentId, null);
        }

        public boolean isNewRequest() {
            return newRequest;
        }

        public boolean isInProgress() {
            return inProgress;
        }

        public boolean isFallback() {
            return fallback;
        }

        public String getPaymentId() {
            return paymentId;
        }

        public String getToken() {
            return token;
        }
    }
}
