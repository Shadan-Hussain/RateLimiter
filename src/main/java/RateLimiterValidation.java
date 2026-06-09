import java.time.Duration;

final class RateLimiterValidation {

    private RateLimiterValidation() {
    }

    static void requireWindowSize(Duration windowSize) {
        if (windowSize == null) {
            throw new IllegalArgumentException("windowSize must not be null");
        }
        if (windowSize.toMillis() <= 0) {
            throw new IllegalArgumentException("windowSize must be greater than zero");
        }
    }

    static void requireRequestsLimit(int requestsLimit) {
        if (requestsLimit <= 0) {
            throw new IllegalArgumentException("requestsLimit must be greater than zero");
        }
    }

    static void requireTokenBucketCapacity(int tokenBucketCapacity) {
        if (tokenBucketCapacity <= 0) {
            throw new IllegalArgumentException("tokenBucketCapacity must be greater than zero");
        }
    }

    static void requireTokenRefillRate(Duration tokenRefillRate) {
        if (tokenRefillRate == null) {
            throw new IllegalArgumentException("tokenRefillRate must not be null");
        }
        if (tokenRefillRate.toMillis() <= 0) {
            throw new IllegalArgumentException("tokenRefillRate must be greater than zero");
        }
    }

    static void requireLeakRate(Duration leakRate) {
        if (leakRate == null) {
            throw new IllegalArgumentException("leakRate must not be null");
        }
        if (leakRate.toMillis() <= 0) {
            throw new IllegalArgumentException("leakRate must be greater than zero");
        }
    }

    static void requireBucketCapacity(int bucketCapacity) {
        if (bucketCapacity <= 0) {
            throw new IllegalArgumentException("bucketCapacity must be greater than zero");
        }
    }
}
