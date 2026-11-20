/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import java.util.function.LongSupplier;

/**
 * One animated value (ADR-010 "Motion"): moves to its target over at most {@link #DURATION_MS} with ease-out cubic,
 * driven by wall-clock time so it is frame-rate independent. When animations are off it jumps to the target.
 */
public final class UiAnim
{
    public static final long DURATION_MS = 150;

    private final LongSupplier clock;
    private final long duration;
    private float from, to;
    private long start;

    public UiAnim(float initial)
    {
        this(initial, DURATION_MS, UiAnim::now);
    }

    /** For tests: a custom clock (milliseconds) and duration. */
    public UiAnim(float initial, long durationMs, LongSupplier clock)
    {
        this.from = this.to = initial;
        this.duration = Math.max(1, Math.min(DURATION_MS, durationMs));
        this.clock = clock;
        this.start = clock.getAsLong() - this.duration;
    }

    /** Sets a new target; animates from the current value. */
    public void target(float value)
    {
        if(value == to)
        {
            return;
        }
        from = get();
        to = value;
        start = clock.getAsLong();
    }

    /** Jumps straight to a value. */
    public void set(float value)
    {
        from = to = value;
        start = clock.getAsLong() - duration;
    }

    public float target()
    {
        return to;
    }

    public float get()
    {
        if(!UiTheme.animations())
        {
            return to;
        }
        float t = Math.min(1F, (clock.getAsLong() - start) / (float)duration);
        return from + (to - from) * easeOutCubic(t);
    }

    public boolean done()
    {
        return !UiTheme.animations() || clock.getAsLong() - start >= duration;
    }

    public static float easeOutCubic(float t)
    {
        float u = 1F - Math.max(0F, Math.min(1F, t));
        return 1F - u * u * u;
    }

    private static long now()
    {
        return System.nanoTime() / 1_000_000L;
    }
}
