package com.voidreclaimer.helper;

/**
 * The watch job's phases, pure (the watch drone, build order step 7; the Watch Drone Calls page, every row as recommended, 2026-11-19): a
 * drone linked to a Charging Pad flies to the pad and watches from there; with no pad where its link says (broken, or its chunk not loaded)
 * it holds still. The phase is not saved: a drone loaded again flies back to its pad and watches on.
 */
public final class Watching {
    public enum Phase { IDLE, TO_PAD, WATCHING, NO_PAD }

    private Watching() {}

    /** The phase after this tick: {@code linked} a pad to watch from, {@code padThere} a Charging Pad is there now, {@code atPad} it reached the pad. */
    public static Phase after(boolean linked, boolean padThere, boolean atPad) {
        if (!linked) {
            return Phase.IDLE;
        }
        if (!padThere) {
            return Phase.NO_PAD;
        }
        return atPad ? Phase.WATCHING : Phase.TO_PAD;
    }

    /** Whether the drone is flying somewhere in this phase (the thrust animation). */
    public static boolean moving(Phase phase) {
        return phase == Phase.TO_PAD;
    }

    /** Whether the drone is waiting in this phase, which its mark says: only with its pad gone. Watching at the pad is its work. */
    public static boolean waiting(Phase phase) {
        return phase == Phase.NO_PAD;
    }
}
