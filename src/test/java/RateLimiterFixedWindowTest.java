import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterFixedWindowTest {

    private static final Instant T0 = Instant.parse("2026-06-09T12:00:00Z");

    @Test
    void allowsUpToLimitThenRejectsExcessRequests() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterFixedWindow limiter = new RateLimiterFixedWindow(Duration.ofSeconds(30), 3);
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }

    @Test
    void allowsAgainAfterWindowRolls() {
        MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
        RateLimiterFixedWindow limiter = new RateLimiterFixedWindow(Duration.ofSeconds(30), 2);
        limiter.clock = clock;

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());

        clock.advanceSeconds(30);

        assertTrue(limiter.tryAcquire());
        assertTrue(limiter.tryAcquire());
        assertFalse(limiter.tryAcquire());
    }
}
