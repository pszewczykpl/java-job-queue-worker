package com.pszewczykpl.jobqueue.domain;

import java.time.Duration;

public final class RetryPolicy {
    private final int maxAttempts;
    private final Duration baseDelay;
    private final Duration maxDelay;

    public RetryPolicy(int maxAttempts, Duration baseDelay, Duration maxDelay) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        if (baseDelay == null || baseDelay.isNegative()) {
            throw new IllegalArgumentException("baseDelay must be non-negative");
        }
        if (maxDelay == null || maxDelay.compareTo(baseDelay) < 0) {
            throw new IllegalArgumentException("maxDelay must be >= baseDelay");
        }
        this.maxAttempts = maxAttempts;
        this.baseDelay = baseDelay;
        this.maxDelay = maxDelay;
    }

    public static RetryPolicy defaultPolicy() {
        return new RetryPolicy(3, Duration.ofMillis(50), Duration.ofSeconds(5));
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public Duration getBaseDelay() {
        return baseDelay;
    }

    public Duration getMaxDelay() {
        return maxDelay;
    }

    public boolean canRetry(int completedAttempts) {
        return completedAttempts < maxAttempts;
    }

    public Duration delayForAttempt(int completedAttempts) {
        if (completedAttempts <= 0) {
            return Duration.ZERO;
        }
        long baseMillis = baseDelay.toMillis();
        long maxMillis = maxDelay.toMillis();
        if (baseMillis == 0L) {
            return Duration.ZERO;
        }
        int shift = Math.min(completedAttempts - 1, 60);
        long multiplier = 1L << shift;
        if (baseMillis > maxMillis / multiplier) {
            return maxDelay;
        }
        return Duration.ofMillis(baseMillis * multiplier);
    }
}
