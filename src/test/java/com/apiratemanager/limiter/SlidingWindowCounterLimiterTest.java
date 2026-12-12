package com.apiratemanager.limiter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class SlidingWindowCounterLimiterTest {

    private static List<Boolean> run(RateLimiter l, String key, long... timesSeconds) {
        List<Boolean> out = new ArrayList<>();
        for (long t : timesSeconds) out.add(l.tryAcquire(key, t * 1000).allowed());
        return out;
    }

    @Test
    void sampleExample1_limit3_window5() {
        var l = new SlidingWindowCounterLimiter(3, 5000);
        // Fixed Window gives [A,A,A,B,A,A]. Sliding: t=6 -> 3*0.8+1=3.4 > 3 blocked; t=7 -> 3*0.6+1=2.8 allowed.
        assertEquals(List.of(true, true, true, false, false, true), run(l, "k", 0, 1, 2, 3, 6, 7));
    }

    @Test
    void boundaryBurstIsBlocked_example2() {
        var l = new SlidingWindowCounterLimiter(3, 5000);
        assertEquals(List.of(true, true, true, false), run(l, "k", 3, 4, 5, 6));
    }

    @Test
    void exercise_limit4_window10() {
        var l = new SlidingWindowCounterLimiter(4, 10_000);
        assertEquals(List.of(true, true, true, true, true, false), run(l, "k", 8, 9, 10, 11, 18, 19));
    }

    @Test
    void independentKeys() {
        var l = new SlidingWindowCounterLimiter(2, 1000);
        assertTrue(l.tryAcquire("A", 0).allowed());
        assertTrue(l.tryAcquire("A", 1).allowed());
        assertFalse(l.tryAcquire("A", 2).allowed());
        assertTrue(l.tryAcquire("B", 2).allowed());
    }

    @Test
    void resetsAfterTwoIdleWindows() {
        var l = new SlidingWindowCounterLimiter(2, 1000);
        l.tryAcquire("A", 0); l.tryAcquire("A", 1);
        assertTrue(l.tryAcquire("A", 5000).allowed());
    }

    @Test
    void exactlyLimitAllowedUnderConcurrency() throws Exception {
        var l = new SlidingWindowCounterLimiter(5, 10_000);
        int threads = 1000;
        var pool = Executors.newFixedThreadPool(threads);
        var start = new CountDownLatch(1);
        var allowed = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            fs.add(pool.submit(() -> {
                start.await();
                if (l.tryAcquire("same-key", 1234).allowed()) allowed.incrementAndGet();
                return null;
            }));
        }
        start.countDown();
        for (var f : fs) f.get();
        pool.shutdown();
        assertEquals(5, allowed.get());
    }
}