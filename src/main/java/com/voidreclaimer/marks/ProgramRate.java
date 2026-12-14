package com.voidreclaimer.marks;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * How often each computer may change its player's HUD ({@code cc.hudRate}, 10 a second): at most that many changes in any second of the
 * server's ticks (20), counted by the computer's id. A change past it is refused, not put off, so a program learns at once that it draws
 * too fast and nothing it drew lands later out of order. Game ticks, not real time: a lagging server lets as many through a tick as one
 * on time. Pure; on the server thread.
 */
public final class ProgramRate {
    /** The window the rate counts over: a second of ticks. */
    public static final int WINDOW = 20;

    private final Map<Integer, ArrayDeque<Long>> stamps = new HashMap<>();

    /** Whether computer {@code computer} may make a change in tick {@code tick}, at most {@code perSecond} a second; a yes counts. */
    public boolean allow(int computer, long tick, int perSecond) {
        ArrayDeque<Long> times = stamps.computeIfAbsent(computer, id -> new ArrayDeque<>());
        while (!times.isEmpty() && times.peekFirst() <= tick - WINDOW) {
            times.pollFirst();
        }
        if (times.size() >= perSecond) {
            return false;
        }
        times.addLast(tick);
        return true;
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
