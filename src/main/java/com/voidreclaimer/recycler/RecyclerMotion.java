package com.voidreclaimer.recycler;

/**
 * How the Recycler looks and sounds as it works, with no game in it: how its rollers gather speed and stop, how much of the item between them still
 * stands there, and when it is heard. Nothing here changes what it gives.
 */
public final class RecyclerMotion {
    /** Degrees the rollers turn in a tick at full speed: a whole turn in two seconds. */
    public static final float TURN = 9f;
    /** The share of its full speed a roller gains, or loses, in a tick. */
    public static final float GAIN = 0.1f;
    /** Ticks between two sounds of grinding: about what one lasts. */
    public static final int GRIND_TICKS = 20;

    private RecyclerMotion() {}

    /** The rollers' speed a tick on, 0 to 1 of the full one: faster while it is {@code working}, and to a stop when it is not. */
    public static float speed(float speed, boolean working) {
        return working ? Math.min(1f, speed + GAIN) : Math.max(0f, speed - GAIN);
    }

    /**
     * How much of the item's height still stands between the rollers, 1 (all of it) to 0, drawn between two ticks' progress ({@code before} and
     * {@code now}, of {@code ticks}). A step back is the next item's beginning, and is not drawn backwards through this one.
     */
    public static float stands(int before, int now, float partialTick, int ticks) {
        float from = Math.min(before, now);
        return Math.clamp(1f - (from + (now - from) * partialTick) / Math.max(1, ticks), 0f, 1f);
    }

    /** Whether a Recycler at work grinds aloud at {@code time}, having last done so at {@code last}: short of power it stops and goes, and is still heard no oftener. */
    public static boolean grinds(long time, long last) {
        return time - last >= GRIND_TICKS;
    }
}
