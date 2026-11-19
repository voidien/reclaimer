package com.voidreclaimer.station;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;

/**
 * One block count for each station, kept for {@code ticks} game ticks and shared by every heart on it. Each heart used to keep its
 * own count on its own clock, so two Anchors holding one station could split two different upkeeps for up to ten seconds after it
 * grew or shrank ({@code docs/known-issues.md}, "Two Anchors share one upkeep"). A station that is gone is forgotten with its
 * key (a weak one). Server thread only.
 *
 * @param <K> what stands for a station: its vessel
 */
final class StationCounts<K> {
    private record Kept(int blocks, long at) {}

    private final Map<K, Kept> kept = new WeakHashMap<>();
    private final int ticks;

    StationCounts(int ticks) {
        this.ticks = ticks;
    }

    /**
     * The count of {@code station} at game time {@code now}: the one kept from the last counting if it is under {@code ticks} old,
     * else {@code count} asked again. A clock that went back (a new world in the same game) counts again.
     */
    int get(K station, long now, ToIntFunction<K> count) {
        Kept last = kept.get(station);
        if (last == null || now < last.at() || now - last.at() >= ticks) {
            last = new Kept(count.applyAsInt(station), now);
            kept.put(station, last);
        }
        return last.blocks();
    }
}
