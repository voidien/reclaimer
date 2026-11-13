package com.voidreclaimer.hull;

/**
 * How a wired hull plate passes Forge Energy on (i007, the owner's answer of 2026-11-13): to a touching plate by evening out, to anything
 * else that takes power by handing it over. Plates work in steps of a few ticks, so a hull of hundreds costs little. Pure, so it can be unit
 * tested.
 */
public final class WirePower {
    /** Ticks between a plate's steps. */
    public static final int STEP = 4;

    private WirePower() {}

    /**
     * What a plate holding {@code mine} hands a touching plate holding {@code theirs} with room for {@code room} more: half the difference
     * (as lights do, {@link LightPower#share}, so a run of plates evens out and power only runs downhill), and at most {@code rate} a step.
     */
    public static int share(int mine, int theirs, int room, int rate) {
        return Math.max(0, Math.min(rate, LightPower.share(mine, theirs, room)));
    }

    /** What a plate holding {@code stored} offers a neighbour that takes power: all it has, at most {@code rate} a step. */
    public static int offer(int stored, int rate) {
        return Math.max(0, Math.min(stored, rate));
    }
}
