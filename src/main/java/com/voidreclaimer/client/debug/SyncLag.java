package com.voidreclaimer.client.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * What a debug lag holds back (i187, 2026-11-12): each thing waits its delay and they come out in the order they went in, whatever the
 * delay was changed to meanwhile, so a later sync never lands before an earlier one. No game classes, so it is unit-tested.
 */
public final class SyncLag<T> {
    private record Held<T>(long due, T what) {}

    private final ArrayDeque<Held<T>> held = new ArrayDeque<>();
    private long delayNanos;

    /** The delay for what is held from now on, in milliseconds; 0 holds nothing. What already waits keeps its own time. */
    public synchronized void setMillis(int millis) {
        delayNanos = Math.max(0, millis) * 1_000_000L;
    }

    public synchronized int millis() {
        return (int) (delayNanos / 1_000_000L);
    }

    /**
     * Holds it and says so; or says no, and the caller handles it now. With the lag off it still holds while older things wait, so the
     * order stays.
     */
    public synchronized boolean hold(long nowNanos, T what) {
        if (delayNanos == 0 && held.isEmpty()) {
            return false;
        }
        held.add(new Held<>(nowNanos + delayNanos, what));
        return true;
    }

    /** Everything whose time has come, oldest first; nothing behind one still waiting. */
    public synchronized List<T> due(long nowNanos) {
        List<T> out = new ArrayList<>();
        while (!held.isEmpty() && held.peek().due() - nowNanos <= 0) {
            out.add(held.poll().what());
        }
        return out;
    }

    public synchronized int waiting() {
        return held.size();
    }

    /** Drops what waits: something newer and whole has arrived, or the world is gone. */
    public synchronized void clear() {
        held.clear();
    }
}
