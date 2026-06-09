# Rate Limiter

A Java library with five rate-limiting strategies. Each implementation exposes a single method — `tryAcquire()` — that returns `true` if the request is allowed and `false` if it should be rejected.

All limiters are **thread-safe** (per instance) and validate constructor arguments.

## Quick start

```java
RateLimiter limiter = new RateLimiterFixedWindow(Duration.ofMinutes(1), 100);

if (limiter.tryAcquire()) {
    // handle request
} else {
    // return 429 Too Many Requests
}
```

Run tests:

```bash
mvn test
```

---

## Common interface

```java
public interface RateLimiter {
    boolean tryAcquire();
}
```

| Return value | Meaning |
|--------------|---------|
| `true`       | Request allowed |
| `false`      | Rate limit exceeded |

---

## Strategy comparison

| Strategy | Basic idea | How it tracks time | Burst behavior | Advantages / disadvantages | Best for |
|----------|------------|--------------------|----------------|----------------------------|----------|
| **Fixed window** | Time is divided into fixed slices from a shared starting time on the clock. Count requests in the current slice; when the slice ends, the counter resets to zero. | Fixed slices on the shared clock — e.g. with a 1-minute window size, slices run 12:00–12:01, 12:01–12:02, always on the minute. | Bursts can slip through at slice edges — e.g. 100 requests at 12:00:59 and another 100 at 12:01:00. | **+** Simple, very low memory, fast<br>**−** Double traffic possible at window boundaries | Simple APIs where you just need "X requests per minute" and don't need perfect smoothness. |
| **Sliding window counter** | Estimate how many requests hit in the last window-size period by combining the current slice (full count) and the previous slice (partial count). | Same fixed slices as fixed window, but the limiter also looks back into the tail of the previous slice. | Smoother than fixed window. Assumes requests were spread evenly across the previous slice (approximation). | **+** Low memory, smoother than fixed window<br>**−** Approximate — can be wrong if traffic is bursty within a slice | A practical default — better boundary behavior without storing every request time. |
| **Sliding window log** | Store the exact time of each allowed request. Drop any that fall outside the rolling time window — the configured interval counting backward from the current moment — then check the count. | Always looks back from right now — e.g. with a 60-second limit, only requests in the trailing 60 seconds ending at this instant count. Not tied to fixed clock slices. | No boundary spike problem. Limit is exact over that trailing interval. | **+** Exact limit, no uniform-distribution guess<br>**−** High memory — stores one timestamp per allowed request | Strict rules like "never more than 50 requests in any 60-second period." |
| **Token bucket** | A bucket holds tokens. Each request uses one token. Tokens refill at a constant rate up to a maximum bucket capacity. | Refill is based on elapsed time since the last check. | Starts full, so bursts are allowed up to bucket capacity, then rate settles to the refill speed. | **+** Controlled bursts, smooth sustained rate, low memory<br>**−** Two parameters to tune (capacity + refill rate); not a hard "X per window" rule | APIs that allow spikes — e.g. a client may send 10 requests at once, then is throttled to a steady rate. |
| **Leaky bucket** | A bucket holds volume. Each request adds one unit of volume. Volume drains at a constant rate. If the bucket would overflow, reject. | Drain is based on elapsed time since the last check. | Starts empty, so rapid requests can fill the bucket in a burst (up to capacity). Once full, only leaks at the constant drain rate — excess requests are rejected. | **+** Allows an initial burst while filling, then spreads traffic so the service behind the limiter is not hit all at once; low memory<br>**−** After the bucket is full, throughput is capped at the leak rate until volume drains | When traffic spikes and you want to protect what sits behind the limiter — your API logic, database, etc. — from being overloaded. |

---

## 1. Fixed window

### Concept

Time is divided into **fixed, equal-sized slices from a shared starting time** on the clock (e.g. every 30 seconds: 12:00:00–12:00:29, 12:00:30–12:00:59). Each slice has its own request counter. When the counter reaches the limit, further requests are rejected until the next slice starts.

```text
|---- window 1 ----|---- window 2 ----|---- window 3 ----|
  10 allowed          counter resets      counter resets
```

**Trade-off:** simple and fast, but a burst can happen at bucket boundaries (e.g. 10 requests at 0:59 and 10 more at 1:00).

### Algorithm

```text
windowNumber = currentTimeMillis / windowSizeMillis

if windowNumber changed → reset counter to 0
if counter >= limit    → reject
else                   → increment counter, allow
```

### Usage

```java
// 100 requests per 1-minute window
RateLimiter limiter = new RateLimiterFixedWindow(
    Duration.ofMinutes(1),
    100
);
```

### Example

**Config:** 3 requests per 30-second window.

```text
12:00:00  request 1  ✓  (count = 1)
12:00:05  request 2  ✓  (count = 2)
12:00:10  request 3  ✓  (count = 3)
12:00:15  request 4  ✗  (count = 3, limit reached)

12:00:30  request 5  ✓  (new window, count resets to 1)
```

The fourth request is rejected because all three slots in the current window are used. At 12:00:30 a new time slice begins and counting starts over.

---

## 2. Sliding window counter

### Concept

Approximates a **true sliding window** ("requests in the last window-size period") using only two fixed clock slices. The current slice counts fully; the previous slice is weighted by how much of it still overlaps the sliding interval.

```text
|<-------- prev window -------->|<-------- curr window -------->|
              |<-------- sliding window (last 30s) ------------>|
              ^^^^^ partially covers    ^^^^^ fully covers
```

The sliding window spans backward from the current moment — it only catches the **tail** of the previous window, not the whole thing.

The previous window assumes **uniform request distribution** (an approximation).

### Algorithm

```text
elapsedMs      = currentTimeMs % windowSizeMs
overlapWeight  = 1 - (elapsedMs / windowSizeMs)
effectiveCount = prevWindowCount × overlapWeight + currWindowCount

if effectiveCount >= limit → reject
else                       → increment curr window, allow
```

`elapsedMs` — how far into the current fixed slice we are.  
`overlapWeight` — what fraction of the previous slice still falls inside the sliding window (partially covers the tail of the previous slice).

### Usage

```java
// 100 requests per rolling 60-second window (approximated)
RateLimiter limiter = new RateLimiterSlidingWindowCounter(
    Duration.ofSeconds(60),
    100
);
```

### Example

**Config:** 10 requests per 30-second sliding window.

```text
Window 1 (12:00:00–12:00:29): 7 requests allowed
Window 2 (12:00:30–12:00:59): 3 requests at 12:00:50 (20s into window 2)

At 12:00:50:
  overlapWeight = 1 - (20/30) = 10/30
  effectiveCount = 7 × (10/30) + 3 = 5.33

  Request 11  ✓  (5.33 < 10)
```

Only ~⅓ of the previous window's 7 requests are estimated to still be inside the sliding window, so the effective count is much lower than the fixed-window total of 10.

---

## 3. Sliding window log

### Concept

Stores a **timestamp for every allowed request**. On each call, discard any entries that fall before the start of the rolling time window (`current time − window size`). If the remaining count is below the limit, the request is allowed.

This is the **exact** sliding window — the window is always the trailing interval ending at the current moment, with no uniform-distribution assumption.

### Algorithm

```text
windowStart = now - windowSize
remove all timestamps before windowStart
if queue.size() >= limit → reject
else                     → add now to queue, allow
```

### Usage

```java
// Exactly 50 requests in any rolling 60-second period
RateLimiter limiter = new RateLimiterSlidingWindowLog(
    Duration.ofSeconds(60),
    50
);
```

### Example

**Config:** 2 requests per 30-second window.

```text
12:00:00  request 1  ✓  log: [12:00:00]
12:00:01  request 2  ✓  log: [12:00:00, 12:00:01]
12:00:02  request 3  ✗  log still has 2 entries

12:00:31  request 4  ✓  12:00:00 is outside the 30s window back from now
                         log: [12:00:01, 12:00:31]
```

At 12:00:02 both slots are taken. At 12:00:31 the rolling window covers 12:00:01–12:00:31, so the entry at 12:00:00 is dropped and one slot opens up.

---

## 4. Token bucket

### Concept

A bucket holds **tokens** that refill at a constant rate, up to a maximum capacity. Each allowed request consumes one token. If no token is available, the request is rejected.

- **Capacity** — max tokens the bucket can hold
- **Refill rate** — rate at which the bucket refills its tokens

Starts **full** (all tokens available).

### Algorithm

```text
elapsed = lastRefillTime == null ? 0 : now - lastRefillTime
tokens += elapsed / refillRateMs
tokens = min(tokens, capacity)
lastRefillTime = now

if tokens < 1 → reject
else          → tokens -= 1, allow
```

### Usage

```java
// Burst up to 10; refills at 1 token per second (sustained ~1 req/s)
RateLimiter limiter = new RateLimiterTokenBucket(
    10,
    Duration.ofSeconds(1)
);
```

### Example

**Config:** capacity = 3, refill = 1 token per second.

```text
t=0s   3 rapid requests  ✓ ✓ ✓   (tokens: 3 → 0)
t=0s   4th request       ✗       (tokens: 0)

t=1s   1 token refilled  ✓       (tokens: 0 → 1 → 0)
t=1s   next request      ✗       (tokens: 0)

t=3s   3 tokens refilled ✓ ✓ ✓   (tokens: 0 → 3 → 0)
```

You can spend all tokens immediately (burst), then tokens trickle back at the refill rate.

---

## 5. Leaky bucket

### Concept

Incoming requests fill the bucket. The bucket **leaks** at a constant rate — volume drains over time. If adding a request would overflow the bucket, `tryAcquire()` returns `false`.

Unlike the token bucket, the leaky bucket starts **empty**. Rapid requests can still **burst** by filling the bucket from 0 up to capacity. Once full, the bucket only drains at the leak rate — new requests are accepted only as volume leaks out.

The goal is to let an initial burst through, then even out traffic so whatever runs **behind** the limiter — your handler code, database, external API — receives work at a steadier pace.

- **Capacity** — volume of requests the bucket can hold
- **Leak rate** — how fast volume drains

### Algorithm

```text
elapsed = lastLeakTime == null ? 0 : now - lastLeakTime
leaked  = elapsed / leakRateMs
volume  = max(0, volume - leaked)
lastLeakTime = now

if volume + 1 > capacity → reject
else                     → volume += 1, allow
```

### Usage

```java
// Bucket capacity of 10; drains at 1 request per second
RateLimiter limiter = new RateLimiterLeakyBucket(
    Duration.ofSeconds(1),
    10
);
```

### Example

**Config:** capacity = 3, leak = 1 request per second.

```text
t=0s   3 rapid requests  ✓ ✓ ✓   (volume: 0 → 3)
t=0s   4th request       ✗       (volume + 1 > 3)

t=1s   1 unit leaked     ✓       (volume: 3 → 2 → 3)
t=1s   next request      ✗

t=2s   1 unit leaked     ✓       (volume: 3 → 2 → 3)
```

After the bucket fills, you can accept roughly one request per leak interval. The initial burst (filling 0 → capacity) is allowed; the leak rate only constrains you once the bucket is full.

### Token bucket vs leaky bucket

| | Token bucket | Leaky bucket |
|--|--------------|--------------|
| Starts | Full (tokens ready) | Empty (space available) |
| On allow | Consume token | Add to volume |
| Over time | Refill tokens | Leak volume |
| Burst | Spend pre-loaded tokens (up to capacity) | Fill empty bucket quickly (up to capacity), then throttle at leak rate |

---

## Constructor validation

Invalid arguments throw `IllegalArgumentException`:

| Parameter | Type | Rule |
|-----------|------|------|
| `windowSize` | `Duration` | Not null, `toMillis() > 0` |
| `requestsLimit` | `int` | `> 0` |
| `tokenBucketCapacity` | `int` | `> 0` |
| `tokenRefillRate` | `Duration` | Not null, `toMillis() > 0` |
| `bucketCapacity` | `int` | `> 0` |
| `leakRate` | `Duration` | Not null, `toMillis() > 0` |

---

## Thread safety

Each limiter uses a `ReentrantLock` around reads and writes of mutable state. A single instance is safe for concurrent `tryAcquire()` calls.

For per-user limiting, use one limiter instance per key (e.g. `ConcurrentHashMap<String, RateLimiter>`).

---

## Testing

Tests use a package-private `Clock` field and a `MutableClock` (in `src/test/java`) to control time without `Thread.sleep()`.

```java
MutableClock clock = new MutableClock(T0, ZoneOffset.UTC);
RateLimiterFixedWindow limiter = new RateLimiterFixedWindow(Duration.ofSeconds(30), 3);
limiter.clock = clock;

assertTrue(limiter.tryAcquire());
clock.advanceSeconds(30);
assertTrue(limiter.tryAcquire());
```

---

## Project structure

```text
src/main/java/
  RateLimiter.java                    # interface
  RateLimiterFixedWindow.java
  RateLimiterSlidingWindowCounter.java
  RateLimiterSlidingWindowLog.java
  RateLimiterTokenBucket.java
  RateLimiterLeakyBucket.java
  RateLimiterValidation.java

src/test/java/
  MutableClock.java
  RateLimiter*Test.java
```
