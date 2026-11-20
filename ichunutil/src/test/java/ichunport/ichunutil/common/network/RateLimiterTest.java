package ichunport.ichunutil.common.network;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest
{
    private static final long SECOND = 1_000_000_000L;

    @Test
    void burstThenRefill()
    {
        AtomicLong now = new AtomicLong();
        RateLimiter limiter = new RateLimiter(3, 2D, now::get);
        UUID a = UUID.randomUUID();
        assertTrue(limiter.tryAcquire(a));
        assertTrue(limiter.tryAcquire(a));
        assertTrue(limiter.tryAcquire(a));
        assertFalse(limiter.tryAcquire(a), "burst exhausted");
        now.addAndGet(SECOND / 2); // +1 token at 2/s
        assertTrue(limiter.tryAcquire(a));
        assertFalse(limiter.tryAcquire(a));
        now.addAndGet(100 * SECOND); // refill caps at capacity
        for(int i = 0; i < 3; i++) assertTrue(limiter.tryAcquire(a));
        assertFalse(limiter.tryAcquire(a));
    }

    @Test
    void sendersAreIndependentAndForgettable()
    {
        AtomicLong now = new AtomicLong();
        RateLimiter limiter = new RateLimiter(1, 1D, now::get);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertTrue(limiter.tryAcquire(a));
        assertFalse(limiter.tryAcquire(a));
        assertTrue(limiter.tryAcquire(b));
        assertEquals(2, limiter.trackedSenders());
        limiter.forget(a);
        limiter.forget(b);
        assertEquals(0, limiter.trackedSenders());
    }

    @Test
    void clockGoingBackwardsDoesNotMintTokens()
    {
        AtomicLong now = new AtomicLong(10 * SECOND);
        RateLimiter limiter = new RateLimiter(1, 1D, now::get);
        UUID a = UUID.randomUUID();
        assertTrue(limiter.tryAcquire(a));
        now.set(0);
        assertFalse(limiter.tryAcquire(a));
    }

    @Test
    void rejectsBadConfig()
    {
        assertThrows(IllegalArgumentException.class, () -> new RateLimiter(0, 1D));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiter(1, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new RateLimiter(1, Double.POSITIVE_INFINITY));
    }
}
