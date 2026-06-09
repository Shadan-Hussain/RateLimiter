import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterLeakyBucketTest {

    private static final Instant T0 = Instant.parse("2026-06-09T12:00:00Z");

    @Test
    void allowsUpToCapacityThenRejectsExcessRequests() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterLeakyBucket limiter = new RateLimiterLeakyBucket(Duration.ofSeconds(1), 3);
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void leaksVolumeAfterElapsedTime() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterLeakyBucket limiter = new RateLimiterLeakyBucket(Duration.ofSeconds(1), 2);
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());

        clock.advanceSeconds(1);

        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void rejectsWhenFractionalVolumeWouldOverflowCapacity() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterLeakyBucket limiter = new RateLimiterLeakyBucket(Duration.ofSeconds(1), 5);
        limiter.clock = clock;

        for (int i = 0; i < 5; i++) {
            assertTrue(limiter.tryAcquire());
        }
        assertFalse(limiter.tryAcquire());

        clock.advanceMillis(500);

        assertFalse(limiter.tryAcquire());

        clock.advanceMillis(500);

        assertTrue(limiter.tryAcquire());
    }
}
