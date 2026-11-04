package com.voidreclaimer.hull;

/**
 * When a ship light shines, and how power runs along a row of them (the owner's answer of 2026-11-04: lights are powered only, dark
 * without Forge Energy). Lights work in steps of a few ticks, so a ship of hundreds costs little. Pure, so it can be unit tested.
 */
public final class LightPower {
    /** Ticks between a light's steps; it pays for all of them at once. */
    public static final int STEP = 10;

    private LightPower() {}

    /** What a light spends to shine for one step. */
    public static int stepCost(int perTick) {
        return perTick * STEP;
    }

    /** Whether it shines this step: switched on, not held off by redstone, and holding a whole step's worth. */
    public static boolean shines(boolean on, boolean redstoneOff, int stored, int perTick) {
        return on && !redstoneOff && stored >= stepCost(perTick);
    }

    /**
     * How much a light holding {@code mine} hands a touching light holding {@code theirs} with room for {@code room} more: half the
     * difference, so a row evens out and power only runs downhill, never back and forth.
     */
    public static int share(int mine, int theirs, int room) {
        if (mine <= theirs + 1) {
            return 0;
        }
        return Math.max(0, Math.min((mine - theirs) / 2, room));
    }
}
