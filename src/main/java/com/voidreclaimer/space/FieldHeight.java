package com.voidreclaimer.space;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The height a seeded field places something at (a wreck, a black hole): within a range of spawn's height and inside the level, evenly
 * over what is left. Pure, so it can be unit tested.
 */
public final class FieldHeight {
    private FieldHeight() {}

    /** How far a placed thing keeps from the level's floor and ceiling, so a wreck fits and a large black hole's edge stays inside. */
    public static final int MARGIN = 64;

    /**
     * A height within {@code range} of {@code spawnY} and from {@code floor} to {@code ceiling}, evenly over the overlap. Where the range
     * never meets the limits it draws exactly what {@code spawnY - range + random.nextInt(2 * range + 1)} did, so a field whose range fits
     * places everything where it did before. It always takes one draw from {@code random}, so what a caller draws next never moves.
     */
    public static int pick(RandomSource random, int spawnY, int range, int floor, int ceiling) {
        long low = Math.max((long) spawnY - range, floor);
        long high = Math.min((long) spawnY + range, ceiling);
        if (low > high) {
            random.nextInt(1);
            return Mth.clamp(spawnY, floor, Math.max(floor, ceiling));
        }
        return (int) (low + random.nextInt((int) (high - low + 1)));
    }
}
