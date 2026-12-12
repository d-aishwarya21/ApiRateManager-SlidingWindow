package com.apiratemanager.limiter;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding Window Counter: keeps counts for the current and previous fixed window and
 * estimates the rolling count as:
 *     estimate = previousCount * (1 - elapsedFractionOfCurrentWindow) + currentCount
 * O(1) time and O(1) space per API key.
 */
public class SlidingWindowCounterLimiter implements RateLimiter {

    private static final double EPS = 1e-9;

    private static final class State {
        long windowId;
        long currentCount;
        long previousCount;
        State(long windowId) { this.windowId = windowId; }
    }

    private final int limit;
    private final long windowMs;
    private final ConcurrentHashMap<String, State> states = new ConcurrentHashMap<>();

    public SlidingWindowCounterLimiter(int limit, long windowMs) {
        if (limit <= 0 || windowMs <= 0) throw new IllegalArgumentException("limit and windowMs must be > 0");
        this.limit = limit;
        this.windowMs = windowMs;
    }

    @Override
    public RateLimitResult tryAcquire(String apiKey, long nowMillis) {
        long windowId = nowMillis / windowMs;
        State s = states.computeIfAbsent(apiKey, k -> new State(windowId));

        synchronized (s) {
            if (windowId > s.windowId) {
                s.previousCount = (windowId == s.windowId + 1) ? s.currentCount : 0;
                s.currentCount = 0;
                s.windowId = windowId;
            }

            double elapsed = (nowMillis % windowMs) / (double) windowMs;
            double estimate = s.previousCount * (1.0 - elapsed) + s.currentCount;

            if (estimate + 1.0 <= limit + EPS) {
                s.currentCount++;
                long remaining = (long) Math.floor(limit - estimate - 1.0 + EPS);
                return new RateLimitResult(true, Math.max(0, remaining), 0);
            }
            long retryAfter = windowMs - (nowMillis % windowMs);
            return new RateLimitResult(false, 0, retryAfter);
        }
    }
}