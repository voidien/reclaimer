package com.voidreclaimer.debug;

import javax.annotation.Nullable;

/**
 * A fixed delay line: each {@link #push} hands back what was pushed {@code delay} pushes earlier, or null while fewer than that have come.
 * The stand-in's path ({@link StandIns}): pushed once a server tick with where its caller is, it gives where the caller was that many ticks
 * ago. Pure, for unit tests.
 */
public final class DelayRing<T> {
    private final Object[] kept;
    private int next;
    private int count;

    public DelayRing(int delay) {
        if (delay < 1) {
            throw new IllegalArgumentException("delay must be at least 1, was " + delay);
        }
        kept = new Object[delay];
    }

    /** Keeps {@code now} and gives back the one pushed {@code delay} pushes ago, or null until there is one. */
    @Nullable
    @SuppressWarnings("unchecked")
    public T push(T now) {
        T out = count == kept.length ? (T) kept[next] : null;
        kept[next] = now;
        next = (next + 1) % kept.length;
        if (count < kept.length) {
            count++;
        }
        return out;
    }

    public int delay() {
        return kept.length;
    }
}
