package com.finflow.exception;

/**
 * Thrown when a client exceeds the allowed request rate as enforced by the
 * Redis sliding-window rate limiter. Callers should inspect the
 * {@code Retry-After} response header to determine when they may retry.
 */
public class RateLimitExceededException extends FinFlowException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public RateLimitExceededException(String message) {
        this(message, -1L);
    }

    /**
     * @return seconds until the rate-limit window resets, or {@code -1} if unknown.
     */
    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
