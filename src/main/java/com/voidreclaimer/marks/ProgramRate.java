package com.voidreclaimer.marks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How often each computer may change its player's HUD ({@code cc.hudRate}, 10 a second): at most that many changes in any second of the
 * server's ticks (20), counted by the computer's id. A change past it is refused, not put off, so a program learns at once that it draws
 * too fast and nothing it drew lands later out of order. Game ticks, not real time: a lagging server lets as many through a tick as one
 * on time. Pure but for the watches a test opens ({@link #watch}); on the server thread.
 */
public final class ProgramRate {
    /** The window the rate counts over: a second of ticks. */
    public static final int WINDOW = 20;

    /** The watches open now: none outside a test. */
    private static final List<Watch> WATCHES = new ArrayList<>();

    private final Map<Integer, ArrayDeque<Long>> stamps = new HashMap<>();

    /** Whether computer {@code computer} may make a change in tick {@code tick}, at most {@code perSecond} a second; a yes counts. */
    public boolean allow(int computer, long tick, int perSecond) {
        ArrayDeque<Long> times = stamps.computeIfAbsent(computer, id -> new ArrayDeque<>());
        while (!times.isEmpty() && times.peekFirst() <= tick - WINDOW) {
            times.pollFirst();
        }
        boolean allowed = times.size() < perSecond;
        if (allowed) {
            times.addLast(tick);
        }
        if (!WATCHES.isEmpty()) {
            for (Watch watch : WATCHES) {
                if (watch.computer == computer) {
                    watch.checks.add(new Check(tick, allowed));
                }
            }
        }
        return allowed;
    }

    /**
     * Keeps every check of computer {@code computer}'s changes, by any rate, from now until {@link Watch#close}: for a test of a real
     * computer, whose queued calls CC runs in whatever ticks its main-thread budget allows, so only the ticks they were counted in say
     * whether a change was past the rate (fix-hud-putall-order).
     */
    public static Watch watch(int computer) {
        Watch watch = new Watch(computer);
        WATCHES.add(watch);
        return watch;
    }

    /** One check: the server tick it was made in and whether the change was let through. */
    public record Check(long tick, boolean allowed) {
    }

    /** The checks of one computer's changes since it opened. */
    public static final class Watch implements AutoCloseable {
        private final int computer;
        private final List<Check> checks = new ArrayList<>();

        private Watch(int computer) {
            this.computer = computer;
        }

        public List<Check> checks() {
            return List.copyOf(checks);
        }

        @Override
        public void close() {
            WATCHES.remove(this);
        }
    }

    /** Forgets every computer whose last change is a window old or more, so the map holds only computers drawing lately. */
    public void forgetIdle(long tick) {
        stamps.values().removeIf(times -> times.isEmpty() || times.peekLast() <= tick - WINDOW);
    }

    /** How many computers it remembers: for a test. */
    public int remembered() {
        return stamps.size();
    }

    public void clear() {
        stamps.clear();
    }
}
