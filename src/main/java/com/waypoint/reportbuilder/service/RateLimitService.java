package com.waypoint.reportbuilder.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Thread-safe per-user token bucket. @Cacheable memoizes method results; it cannot atomically increment a quota.
 */
@Service
public class RateLimitService {
    private final Cache<Long, TokenBucket> buckets;
    private final long capacity;
    private final long refillTokens;
    private final long refillPeriodNanos;

    public RateLimitService(@Value("${app.rate-limit.capacity:60}") long capacity,
            @Value("${app.rate-limit.refill-tokens:1}") long refillTokens,
            @Value("${app.rate-limit.refill-period-seconds:1}") long refillSeconds,
            @Value("${app.rate-limit.cache-max-users:100000}") long maxUsers,
            @Value("${app.rate-limit.cache-expire-minutes:30}") long expireMinutes) {
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillPeriodNanos = Math.max(1, TimeUnit.SECONDS.toNanos(refillSeconds));
        this.buckets = Caffeine.newBuilder().maximumSize(maxUsers).expireAfterAccess(Duration.ofMinutes(expireMinutes))
                .build();
    }

    public boolean tryAcquire(Long userId) {
        TokenBucket bucket = buckets.get(userId, ignored -> new TokenBucket(capacity));
        return bucket.tryConsume(refillTokens, refillPeriodNanos);
    }

    static final class TokenBucket {
        private final long capacity;
        private double tokens;
        private long lastRefillNanos = System.nanoTime();

        TokenBucket(long capacity) {
            this.capacity = capacity;
            this.tokens = capacity;
        }

        synchronized boolean tryConsume(long refillTokens, long refillPeriodNanos) {
            long now = System.nanoTime();
            long elapsed = Math.max(0, now - lastRefillNanos);
            double refill = (double) elapsed / refillPeriodNanos * refillTokens;
            tokens = Math.min(capacity, tokens + refill); // hard ceiling prevents arithmetic overflow from long idle
                                                          // times.
            lastRefillNanos = now;
            if (tokens < 1)
                return false;
            tokens -= 1;
            return true;
        }
    }
}
