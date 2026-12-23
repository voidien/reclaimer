package com.voidreclaimer.client.input;

/**
 * Whether a press of the use key is the Waker's, from its first click to its release, and when the server hears of it. As with a parked
 * body ({@link UsePress}) the first click decides: a press that began on a door, a locker or a body stays theirs however the look moves on,
 * and one the Waker has opens nothing it sweeps over. A tap says nothing to the server. Pure: the client asks and does.
 */
public final class WakerPress {
    /** How long the key is held before it counts as holding it, in ticks. */
    static final int HOLD_TICKS = 5;

    /** What to tell the server this tick. */
    public enum Word { NOTHING, HELD, LET_GO }

    private boolean down;
    private boolean mine;
    private boolean told;
    private int ticks;

    /** A click of the key, the first of its press or a repeat, with the Waker free to take it or not. Whether the press is the Waker's. */
    public boolean click(boolean free) {
        if (!down) {
            down = true;
            mine = free;
        }
        return mine;
    }

    /** Whether the press now down is the Waker's. */
    public boolean mine() {
        return mine;
    }

    /** A tick, with the key still down or not, and the pack still on the body or not. */
    public Word tick(boolean held, boolean fitted) {
        if (!held) {
            down = false;
        }
        if (!held || !fitted) {
            boolean heard = told;
            mine = false;
            told = false;
            ticks = 0;
            return heard ? Word.LET_GO : Word.NOTHING;
        }
        if (mine && !told && ++ticks >= HOLD_TICKS) {
            told = true;
            return Word.HELD;
        }
        return Word.NOTHING;
    }

    /** Another world: the server there has heard nothing. */
    public void reset() {
        tick(false, false);
    }
}
