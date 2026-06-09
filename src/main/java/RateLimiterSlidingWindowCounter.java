import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;
public class RateLimiterSlidingWindowCounter implements RateLimiter {

    private final ReentrantLock lock = new ReentrantLock();
    Clock clock = Clock.systemUTC();
    private long lastWindowNumber;
    private final Duration windowSize;
    private final int requestsLimit;
    private int requestsInSecondLastWindow;
    private int requestsInLastWindow;

    public RateLimiterSlidingWindowCounter(Duration windowSize, int requestsLimit) {
        RateLimiterValidation.requireWindowSize(windowSize);
        RateLimiterValidation.requireRequestsLimit(requestsLimit);
        this.windowSize = windowSize;
        this.requestsLimit = requestsLimit;
        lastWindowNumber = -1;
        requestsInSecondLastWindow = 0;
        requestsInLastWindow = 0;
    }

    @Override
    public boolean tryAcquire() {
        Instant now = clock.instant();
        long epochMs = now.toEpochMilli();
        long windowSizeMs = windowSize.toMillis();
        long curWindowNumber = epochMs / windowSizeMs;
        long elapsedMs = epochMs % windowSizeMs;
        double overlapWeight = 1.0 - ((double) elapsedMs / windowSizeMs);

        lock.lock();
        try {
            if (curWindowNumber > lastWindowNumber) {
                if (curWindowNumber == lastWindowNumber + 1) {
                    requestsInSecondLastWindow = requestsInLastWindow;
                } else {
                    requestsInSecondLastWindow = 0;
                }
                requestsInLastWindow = 0;
                lastWindowNumber = curWindowNumber;
            }

            double effectiveCount = requestsInSecondLastWindow * overlapWeight + requestsInLastWindow;

            if (effectiveCount >= requestsLimit) {
                return false;
            }

            requestsInLastWindow++;
            return true;
        } finally {
            lock.unlock();
        }
    }
}
