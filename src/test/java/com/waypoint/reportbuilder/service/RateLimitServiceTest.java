package com.waypoint.reportbuilder.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RateLimitServiceTest {
    @Test
    void concurrentRequestsCannotConsumeMoreTokensThanTheBucketCapacity() throws Exception {
        RateLimitService limiter = new RateLimitService(20, 1, 86400, 100, 60);
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        List<Future<?>> tasks = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            tasks.add(pool.submit(() -> {
                try {
                    start.await();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    return;
                }
                if (limiter.tryAcquire(99L))
                    accepted.incrementAndGet();
            }));
        }
        start.countDown();
        for (Future<?> task : tasks)
            task.get(5, TimeUnit.SECONDS);
        pool.shutdownNow();
        assertThat(accepted.get()).isEqualTo(20);
    }

    @Test
    void userBucketConsumesTokensAndRejectsBurstAfterCapacity() {
        RateLimitService limiter = new RateLimitService(2, 1, 3600, 100, 60);
        assertThat(limiter.tryAcquire(7L)).isTrue();
        assertThat(limiter.tryAcquire(7L)).isTrue();
        assertThat(limiter.tryAcquire(7L)).isFalse();
        assertThat(limiter.tryAcquire(8L)).isTrue(); // users have independent buckets.
    }
}
