import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimiterValidationTest {

    @Test
    void rejectsInvalidWindowSize() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterFixedWindow(null, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterFixedWindow(Duration.ZERO, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterFixedWindow(Duration.ofMillis(-1), 10));
    }

    @Test
    void rejectsInvalidRequestsLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterFixedWindow(Duration.ofSeconds(30), 0));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterFixedWindow(Duration.ofSeconds(30), -1));
    }

    @Test
    void rejectsInvalidTokenBucketArgs() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterTokenBucket(0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterTokenBucket(10, null));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterTokenBucket(10, Duration.ZERO));
    }

    @Test
    void rejectsInvalidLeakyBucketArgs() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterLeakyBucket(null, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterLeakyBucket(Duration.ZERO, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimiterLeakyBucket(Duration.ofSeconds(1), 0));
    }

    @Test
    void acceptsValidArgs() {
        assertDoesNotThrow(() -> new RateLimiterFixedWindow(Duration.ofSeconds(30), 10));
        assertDoesNotThrow(() -> new RateLimiterSlidingWindowCounter(Duration.ofSeconds(30), 10));
        assertDoesNotThrow(() -> new RateLimiterSlidingWindowLog(Duration.ofSeconds(30), 10));
        assertDoesNotThrow(() -> new RateLimiterTokenBucket(10, Duration.ofSeconds(1)));
        assertDoesNotThrow(() -> new RateLimiterLeakyBucket(Duration.ofSeconds(1), 10));
    }
}
