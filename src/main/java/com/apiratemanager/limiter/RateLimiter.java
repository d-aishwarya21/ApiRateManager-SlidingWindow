package com.apiratemanager.limiter;

/** Common interface all three algorithms implement. */
public interface RateLimiter {
    RateLimitResult tryAcquire(String apiKey, long nowMillis);
}