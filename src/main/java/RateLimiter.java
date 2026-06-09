public interface RateLimiter {
    boolean tryAcquire();
}
