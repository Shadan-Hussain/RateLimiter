import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.locks.ReentrantLock;
public class RateLimiterFixedWindow implements RateLimiter {

    private final ReentrantLock lock = new ReentrantLock();
    Clock clock = Clock.systemUTC();
    private long lastWindowNumber;
    private final Duration windowSize;
    private final int requestsLimit;
    private int requestsInLastWindow;

    public RateLimiterFixedWindow(Duration windowSize, int requestsLimit) {
        RateLimiterValidation.requireWindowSize(windowSize);
        RateLimiterValidation.requireRequestsLimit(requestsLimit);
        this.windowSize = windowSize;
        this.requestsLimit = requestsLimit;
        lastWindowNumber = -1;
        requestsInLastWindow = 0;
    }

    @Override
    public boolean tryAcquire() {
        Instant now = clock.instant();
        long epochMs = now.toEpochMilli();
        long windowSizeMs = windowSize.toMillis();
        long curWindowNumber = epochMs / windowSizeMs;

        lock.lock();
        try {
            if (curWindowNumber != lastWindowNumber) {
                lastWindowNumber = curWindowNumber;
                requestsInLastWindow = 0;
            }
            if (requestsInLastWindow >= requestsLimit) {
                return false;
            }
            requestsInLastWindow++;
            return true;
        } finally {
            lock.unlock();
        }
    }
}
