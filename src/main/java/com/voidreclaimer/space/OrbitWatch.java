package com.voidreclaimer.space;

import javax.annotation.Nullable;

/**
 * Whether a vessel round a black hole is in orbit, held by its Station Anchor, or neither, over time (black holes Phase 5), as a pure
 * machine fed one sample a second. A verdict ({@link OrbitRules#judge}) read once can flicker: a vessel whose closest pass lies on the
 * inner band's line wobbles across it by a percent or two a lap, and a short burn throws one sample off. So the state changes only after
 * a run of samples that agree: {@code enterSeconds} in orbit, in a row, to come into orbit, and {@code leaveSeconds} not in orbit, in a
 * row, to leave it. A closest pass under the black hole's edge leaves at once: that vessel is falling in. A sample taken just as a vessel
 * arrived is skipped (Sable gives a ship found in a tick 90% of its speed, and an Anchor's first tick after a load can misread), and one
 * whose Anchor holds it is {@link State#HELD} at once, whatever its verdict: the hold takes its speed off after the pull, so its verdict
 * reads as a fall. The numbers are the caller's; no balance is decided here.
 */
public final class OrbitWatch {
    /**
     * Where a vessel stands round a black hole: in none of these, in orbit, or held still by its Station Anchor. A fixed set: the
     * standings the owner's answer of 2026-11-08 names (an orbit, or a station an Anchor holds).
     */
    public enum State {
        NONE, ORBIT, HELD
    }

    /**
     * One sample of a vessel round a black hole.
     *
     * @param orbits      its verdict is in orbit ({@link OrbitRules.Verdict#orbits})
     * @param underEdge   its closest pass lies under the black hole's edge: it falls in
     * @param held        a Station Anchor aboard holds it this second
     * @param justArrived it was loaded or found this second, so its speed may not be its own yet
     */
    public record Sample(boolean orbits, boolean underEdge, boolean held, boolean justArrived) {
    }

    /** A change of standing, from {@code from} to {@code to}. */
    public record Change(State from, State to) {
    }

    private final int enterSeconds;
    private final int leaveSeconds;
    private State state = State.NONE;
    /** Samples in a row that disagree with the standing: in orbit while not in it, or not in orbit while in it. */
    private int against;

    /** A watch that comes into orbit after {@code enterSeconds} samples in a row and leaves it after {@code leaveSeconds}; both at least 1. */
    public OrbitWatch(int enterSeconds, int leaveSeconds) {
        if (enterSeconds < 1 || leaveSeconds < 1) {
            throw new IllegalArgumentException("an orbit watch needs at least one sample to come into or leave orbit: " + enterSeconds + ", " + leaveSeconds);
        }
        this.enterSeconds = enterSeconds;
        this.leaveSeconds = leaveSeconds;
    }

    public State state() {
        return state;
    }

    /** Samples in a row so far that disagree with the standing: the run toward a change ({@code debug orbit}). */
    public int against() {
        return against;
    }

    /**
     * How many samples in a row change the standing from here: {@code enterSeconds} out of orbit, {@code leaveSeconds} in it; 0 while
     * held, which the first sample not held lets go.
     */
    public int needed() {
        return switch (state) {
            case NONE -> enterSeconds;
            case ORBIT -> leaveSeconds;
            case HELD -> 0;
        };
    }

    /**
     * The run toward a change, as {@code debug orbit} says it: "3 of 5 looks in a row toward coming into orbit", "1 of 5 looks in a row
     * toward leaving it", or, held, "held: the first look not held lets it go".
     */
    public String progress() {
        return switch (state) {
            case NONE -> against + " of " + enterSeconds + " looks in a row toward coming into orbit";
            case ORBIT -> against + " of " + leaveSeconds + " looks in a row toward leaving it";
            case HELD -> "held: the first look not held lets it go";
        };
    }

    /** Takes one sample and says how the standing changed, or null for no change. */
    @Nullable
    public Change feed(Sample sample) {
        if (sample.justArrived()) {
            return null;
        }
        if (sample.held()) {
            return become(State.HELD);
        }
        if (state == State.HELD) {
            // Let go: from rest it falls, and it comes into orbit only as any vessel does.
            return become(State.NONE);
        }
        if (state == State.ORBIT && sample.underEdge()) {
            return become(State.NONE);
        }
        boolean agrees = sample.orbits() == (state == State.ORBIT);
        if (agrees) {
            against = 0;
            return null;
        }
        against++;
        if (state == State.NONE && against >= enterSeconds) {
            return become(State.ORBIT);
        }
        if (state == State.ORBIT && against >= leaveSeconds) {
            return become(State.NONE);
        }
        return null;
    }

    @Nullable
    private Change become(State to) {
        against = 0;
        if (to == state) {
            return null;
        }
        Change change = new Change(state, to);
        state = to;
        return change;
    }
}
