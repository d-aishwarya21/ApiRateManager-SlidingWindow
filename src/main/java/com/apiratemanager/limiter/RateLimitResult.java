package com.apiratemanager.limiter;

/** Allowed -> HTTP 200, blocked -> HTTP 429 with Retry-After. */
public record RateLimitResult(boolean allowed, long remaining, long retryAfterMs) { }