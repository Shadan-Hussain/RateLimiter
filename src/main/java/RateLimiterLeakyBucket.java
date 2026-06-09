import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;

public class RateLimiterLeakyBucket implements RateLimiter {

    private final ReentrantLock lock = new ReentrantLock();
    Clock clock = Clock.systemUTC();
    private Instant lastLeakTime;
    private double requestsVolume;
    private final double bucketCapacity;
    private final Duration leakRate;

    public RateLimiterLeakyBucket(Duration leakRate, int bucketCapacity) {
        RateLimiterValidation.requireLeakRate(leakRate);
        RateLimiterValidation.requireBucketCapacity(bucketCapacity);
        this.leakRate = leakRate;
        this.bucketCapacity = bucketCapacity;
        requestsVolume = 0.0;
    }

    @Override
    public boolean tryAcquire() {
        Instant now = clock.instant();
        double leakRateMs = leakRate.toMillis();

        lock.lock();
        try {
            double elapsedMs = 0;
            if (lastLeakTime != null) {
                elapsedMs = Duration.between(lastLeakTime, now).toMillis();
            }

            if (elapsedMs > 0) {
                double leakedVolume = elapsedMs / leakRateMs;
                requestsVolume = Math.max(0, requestsVolume - leakedVolume);
            }
            lastLeakTime = now;

            if (requestsVolume + 1.0 > bucketCapacity) {
                return false;
            }
            requestsVolume += 1.0;
            return true;
        } finally {
            lock.unlock();
        }
    }
}
