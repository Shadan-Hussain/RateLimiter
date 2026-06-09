import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTokenBucketTest {

    private static final Instant T0 = Instant.parse("2026-06-09T12:00:00Z");

    @Test
    void allowsUpToCapacityThenRejectsExcessRequests() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterTokenBucket limiter = new RateLimiterTokenBucket(3, Duration.ofSeconds(1));
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void refillsTokensAfterElapsedTime() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterTokenBucket limiter = new RateLimiterTokenBucket(2, Duration.ofSeconds(1));
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());

        clock.advanceSeconds(1);

        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }
}
