import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

public class RateLimiterTokenBucket implements RateLimiter {

    private final ReentrantLock lock = new ReentrantLock();
    Clock clock = Clock.systemUTC();
    private Instant lastRefillTime;
    private double tokens;
    private final double tokenBucketCapacity;
    private final Duration tokenRefillRate;

    public RateLimiterTokenBucket(int tokenBucketCapacity, Duration tokenRefillRate) {
        RateLimiterValidation.requireTokenBucketCapacity(tokenBucketCapacity);
        RateLimiterValidation.requireTokenRefillRate(tokenRefillRate);
        this.tokenBucketCapacity = tokenBucketCapacity;
        this.tokenRefillRate = tokenRefillRate;
        tokens = tokenBucketCapacity;
    }

    @Override
    public boolean tryAcquire() {
        Instant now = clock.instant();
        double tokenRefillRateMs = tokenRefillRate.toMillis();

        lock.lock();
        try {
            double elapsedMs = 0;
            if (lastRefillTime != null) {
                elapsedMs = Duration.between(lastRefillTime, now).toMillis();
            }

            if (elapsedMs > 0) {
                double refillTokens = elapsedMs / tokenRefillRateMs;
                tokens = Math.min(tokens + refillTokens, tokenBucketCapacity);
            }
            lastRefillTime = now;

            if (tokens < 1.0) {
                return false;
            }
            tokens -= 1.0;
            return true;
        } finally {
            lock.unlock();
        }
    }
}
