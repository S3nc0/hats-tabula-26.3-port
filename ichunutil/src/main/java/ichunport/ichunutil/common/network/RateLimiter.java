/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * New in the port: replaces the unthrottled packet handling of the original PacketChannel.
 */
package ichunport.ichunutil.common.network;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Per-sender token bucket. Each sender may burst up to {@code capacity} requests and is refilled at
 * {@code refillPerSecond}. Callers must call {@link #forget(UUID)} when a sender disconnects so the map stays bounded
 * by the number of online players.
 */
public final class RateLimiter
{
    private final double capacity;
    private final double refillPerNano;
    private final LongSupplier nanoClock;
    private final Map<UUID, Bucket> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int capacity, double refillPerSecond)
    {
        this(capacity, refillPerSecond, System::nanoTime);
    }

    RateLimiter(int capacity, double refillPerSecond, LongSupplier nanoClock)
    {
        if(capacity <= 0 || refillPerSecond <= 0 || Double.isNaN(refillPerSecond) || Double.isInfinite(refillPerSecond))
        {
            throw new IllegalArgumentException("capacity and refillPerSecond must be positive and finite");
        }
        this.capacity = capacity;
        this.refillPerNano = refillPerSecond / 1_000_000_000D;
        this.nanoClock = nanoClock;
    }

    /** @return true if the request is allowed (and consumes one token), false if it should be dropped. */
    public boolean tryAcquire(UUID sender)
    {
        long now = nanoClock.getAsLong();
        Bucket bucket = buckets.computeIfAbsent(sender, k -> new Bucket(capacity, now));
        synchronized(bucket)
        {
            long elapsed = Math.max(0L, now - bucket.lastRefill);
            bucket.tokens = Math.min(capacity, bucket.tokens + elapsed * refillPerNano);
            bucket.lastRefill = now;
            if(bucket.tokens >= 1D)
            {
                bucket.tokens -= 1D;
                return true;
            }
            return false;
        }
    }

    public void forget(UUID sender)
    {
        buckets.remove(sender);
    }

    int trackedSenders()
    {
        return buckets.size();
    }

    private static final class Bucket
    {
        private double tokens;
        private long lastRefill;

        private Bucket(double tokens, long lastRefill)
        {
            this.tokens = tokens;
            this.lastRefill = lastRefill;
        }
    }
}
