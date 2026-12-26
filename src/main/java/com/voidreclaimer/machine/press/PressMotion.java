package com.voidreclaimer.machine.press;

/**
 * How the Powered Press looks as it works, with no game in it: its ram's place for a stroke's progress, how a client's ram follows what the server
 * tells it, how high a thing on a pad stands under the ram, and when its lights go out. Nothing here changes what it makes.
 */
public final class PressMotion {
    /** Shares of a stroke: the ram is down from the first to the second, and up again at the stroke's end, when what it made is there. */
    public static final float HIT = 0.7f, LEAVE = 0.8f;
    /** How far the ram comes down, in blocks. The pads' lights on it are 3.25 pixels over the pads. */
    public static final float TRAVEL = 3f / 16f;
    /** The room between the pads and the ram when it is up, in blocks. */
    public static final float ROOM = 3.25f / 16f;
    /** Ticks its lights stay on once it stops: a press fed one thing at a time does not flicker. */
    public static final int LIGHT_TICKS = 20;
    /** The most ticks a client's ram waits for the server's count, which is told every ten. */
    private static final int WAIT = 10;

    private PressMotion() {}

    /** How far down the ram is, 0 (up) to 1, with {@code done} of the stroke done, 0 to 1. It gathers speed as it falls. */
    public static float down(float done) {
        if (done <= 0f || done >= 1f) {
            return 0f;
        }
        if (done < HIT) {
            float fallen = done / HIT;
            return fallen * fallen * fallen;
        }
        if (done <= LEAVE) {
            return 1f;
        }
        float risen = (done - LEAVE) / (1f - LEAVE);
        return 1f - risen * risen * (3f - 2f * risen);
    }

    /** The tick of a stroke of {@code ticks} at which the ram hits what lies on the pads: its sound. */
    public static int hitTick(int ticks) {
        return Math.round(HIT * ticks);
    }

    /**
     * The tick of the stroke a client draws next, {@code drawn} the one it draws and {@code told} the server's as far as it knows. Behind, it
     * catches up; a little ahead (the press is short of power, so it stops and goes), it waits; far ahead, a new stroke has begun or this one was
     * broken off, and the ram goes back the way it came unless it was up already.
     */
    public static int follow(int drawn, int told, int ticks) {
        if (drawn <= told) {
            return Math.min(told, drawn + Math.max(1, (told - drawn + 3) / 4));
        }
        if (told > 0 && drawn - told <= Math.min(WAIT, ticks / 2)) {
            return drawn;
        }
        return drawn > LEAVE * ticks ? told : Math.max(told, drawn - Math.max(1, ticks / 8));
    }

    /** How far down the ram is between two ticks' drawing. A step into the next stroke is not drawn backwards through the last. */
    public static float between(int before, int now, float partialTick, int ticks) {
        float from = now < before && before > LEAVE * ticks ? 0f : before;
        return down((from + (now - from) * partialTick) / Math.max(1, ticks));
    }

    /** How high a thing {@code height} blocks high stands on its pad with the ram {@code down}: the ram presses it flat. */
    public static float height(float height, float down) {
        return Math.min(height, ROOM - TRAVEL * down);
    }

    /**
     * The slot whose thing lies on each pad, -1 for none, {@code counts} how many things are in each slot, the pads' first and then the output's: a
     * pad's own thing, waiting to be pressed, and on the empty pads what it made, one thing a pad in the output's order, for as many as there are.
     */
    public static int[] lying(int[] counts) {
        int[] lying = new int[PressRules.PADS];
        int slot = PressRules.PADS, used = 0;
        for (int pad = 0; pad < PressRules.PADS; pad++) {
            if (counts[pad] > 0) {
                lying[pad] = pad;
                continue;
            }
            while (slot < counts.length && used >= counts[slot]) {
                slot++;
                used = 0;
            }
            lying[pad] = slot < counts.length ? slot : -1;
            used++;
        }
        return lying;
    }

    /** Whether its lights are on: at once when it works ({@code idle} 0), and until it has not for {@link #LIGHT_TICKS}. */
    public static boolean lit(boolean lit, int idle) {
        return idle == 0 || lit && idle < LIGHT_TICKS;
    }
}
