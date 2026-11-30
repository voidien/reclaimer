package com.voidreclaimer.tether;

/** Server-only, transient: whether the recall key is held and for how long. */
public final class RecallState {
    boolean holding;
    int holdTicks;

    /** Whether the recall key is held now, as the last recall key payload said (read by {@code debug tether}). */
    public boolean holding() {
        return holding;
    }

    /** How many ticks in a row the recall key has been held; 0 once it is let go. */
    public int holdTicks() {
        return holdTicks;
    }
}
