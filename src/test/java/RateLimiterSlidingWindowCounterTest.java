import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterSlidingWindowCounterTest {

    private static final Instant T0 = Instant.parse("2026-06-09T12:00:00Z");

    @Test
    void allowsUpToLimitThenRejectsExcessRequests() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterSlidingWindowCounter limiter = new RateLimiterSlidingWindowCounter(Duration.ofSeconds(30), 3);
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void blendsPreviousWindowUsingOverlapWeight() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterSlidingWindowCounter limiter = new RateLimiterSlidingWindowCounter(Duration.ofSeconds(30), 10);
        limiter.clock = clock;

        for (int i = 0; i < 7; i++) {
            assertTrue(limiter.tryAcquire());
        }

        clock.advanceSeconds(30);

        for (int i = 0; i < 3; i++) {
            assertTrue(limiter.tryAcquire());
        }

        clock.advanceSeconds(20);

        assertTrue(limiter.tryAcquire());
    }
}
