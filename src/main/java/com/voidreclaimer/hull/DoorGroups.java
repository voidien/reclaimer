package com.voidreclaimer.hull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Doors made of many blocks (the owner's answers of 2026-11-04): touching hatches facing the same way join into one door, up to
 * {@link #MOST} blocks (16 x 16), so a shuttle fits through. How a door is found, how far and how fast it moves, and how far open it is,
 * which a computer may set anywhere from shut to open and at any speed in range. Pure, so it can be unit tested.
 */
public final class DoorGroups {
    /** The most blocks one door joins: a 16 x 16 hangar door. */
    public static final int MOST = 256;
    /** Ticks a door takes to slide one block at speed 1, and the shortest and longest a whole slide may take then. */
    public static final int TICKS_PER_BLOCK = 4;
    public static final int FASTEST = 10;
    public static final int SLOWEST = 40;
    /** The speeds a computer may set, as a share of the usual. */
    public static final float SLOWEST_SPEED = 0.25f;
    public static final float FASTEST_SPEED = 4f;

    private DoorGroups() {}

    /** Every block joined to {@code start}, it first, nearest first, at most {@code limit}. */
    public static <P> List<P> flood(P start, Function<P, List<P>> joined, int limit) {
        List<P> found = new ArrayList<>();
        Set<P> seen = new HashSet<>();
        Deque<P> next = new ArrayDeque<>();
        next.add(start);
        seen.add(start);
        while (!next.isEmpty() && found.size() < limit) {
            P at = next.poll();
            found.add(at);
            for (P neighbour : joined.apply(at)) {
                if (seen.add(neighbour)) {
                    next.add(neighbour);
                }
            }
        }
        return found;
    }

    /** How many blocks a door spans along one axis, given each block's place on it: how far it slides to clear the opening. */
    public static int extent(List<Integer> places) {
        if (places.isEmpty()) {
            return 0;
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int place : places) {
            min = Math.min(min, place);
            max = Math.max(max, place);
        }
        return max - min + 1;
    }

    /** A speed a computer asked for, kept in range. */
    public static float speed(double asked) {
        return (float) Math.max(SLOWEST_SPEED, Math.min(FASTEST_SPEED, Double.isNaN(asked) ? 1.0 : asked));
    }

    /** How far open a computer asked for, kept between shut (0) and open (1). */
    public static float openness(double asked) {
        return (float) Math.max(0.0, Math.min(1.0, Double.isNaN(asked) ? 0.0 : asked));
    }

    /** How far open a door that settles ({@code SlidingHatches.settle}) was, of its blocks' own shares: the first that differs from {@code to}, or {@code to} if none does. */
    static float settledFrom(List<Float> were, float to) {
        for (float was : were) {
            if (was != to) {
                return was;
            }
        }
        return to;
    }

    /** Ticks a door that slides {@code travel} blocks takes to go all the way, open to shut or back, at {@code speed}. */
    public static float duration(int travel, float speed) {
        return Math.max(FASTEST, Math.min(SLOWEST, travel * TICKS_PER_BLOCK)) / Math.max(SLOWEST_SPEED, speed);
    }

    /**
     * How far open a door is, {@code elapsed} ticks after it set off from {@code from} toward {@code to}, taking {@code fullDuration}
     * ticks to go all the way. Eased, so it starts and stops gently.
     */
    public static float between(float from, float to, float elapsed, float fullDuration) {
        float span = Math.abs(to - from) * fullDuration;
        if (span <= 0f) {
            return to;
        }
        float t = Math.max(0f, Math.min(1f, elapsed / span));
        return from + (to - from) * (t * t * (3f - 2f * t));
    }

    /**
     * Whether a door is shut and its panels at rest, {@code elapsed} ticks after it set off from {@code from} toward {@code to}: then
     * nothing of it moves until it is told to, so the chunk mesh can draw it like any block (the owner's answer of 2026-12-01, row
     * n1201d-perf-hatch-mesh). A door on its way shut, or shut only partway, is not.
     */
    public static boolean shutAndStill(float from, float to, float elapsed, float fullDuration) {
        return to <= 0f && between(from, to, elapsed, fullDuration) <= 0f;
    }

    /**
     * Whether a door's block lets things through with the door {@code openness} open: the panels slide toward the wall, so the blocks
     * farthest from it clear first, a whole block at a time. {@code fromWall} counts from the block nearest the wall, 0, to the far
     * edge, {@code width} - 1.
     */
    public static boolean clear(int fromWall, int width, float openness) {
        int cleared = (int) Math.floor(openness * width + 1e-4);
        return fromWall >= width - cleared;
    }
}
