package com.voidreclaimer.client.input;

/** Leaving a shell takes two presses of the key, close together, so a stray press does not end a link. */
final class LeaveConfirm {
    /** Ticks a first press waits for the second. */
    static final int WINDOW_TICKS = 60;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private long armedAt = NEVER;

    /** A press at {@code tick}: true when it is the second, so the shell should be left now. */
    boolean press(long tick) {
        // A press armed at a later tick than this one is from another player's clock (a new world, a respawn): it counts for nothing.
        if (tick >= armedAt && tick - armedAt <= WINDOW_TICKS) {
            armedAt = NEVER;
            return true;
        }
        armedAt = tick;
        return false;
    }

    /** Whether a first press is waiting for its second (it may have run out of time; only a press finds that out). */
    boolean armed() {
        return armedAt != NEVER;
    }

    /** Forgets a first press, as on leaving a world. */
    void reset() {
        armedAt = NEVER;
    }
}
