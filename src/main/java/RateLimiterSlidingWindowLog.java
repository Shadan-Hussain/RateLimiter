import java.time.Clock;
import java.time.Duration;
import java.time.Instant;import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.locks.ReentrantLock;

public class RateLimiterSlidingWindowLog implements RateLimiter {

    private final ReentrantLock lock = new ReentrantLock();
    Clock clock = Clock.systemUTC();
    private final Queue<Instant> windowRequests;
    private final Duration windowSize;
    private final int requestsLimit;

    public RateLimiterSlidingWindowLog(Duration windowSize, int requestsLimit) {
        RateLimiterValidation.requireWindowSize(windowSize);
        RateLimiterValidation.requireRequestsLimit(requestsLimit);
        this.windowSize = windowSize;
        this.requestsLimit = requestsLimit;
        windowRequests = new ArrayDeque<>();
    }

    @Override
    public boolean tryAcquire() {
        Instant now = clock.instant();
        Instant windowStart = now.minus(windowSize);

        lock.lock();
        try {
            while (!windowRequests.isEmpty() && windowRequests.peek().isBefore(windowStart)) {
                windowRequests.poll();
            }
            if (windowRequests.size() >= requestsLimit) {
                return false;
            }
            windowRequests.add(now);
            return true;
        } finally {
            lock.unlock();
        }
    }
}
