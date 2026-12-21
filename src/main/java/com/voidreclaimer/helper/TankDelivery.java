package com.voidreclaimer.helper;

import java.util.function.Predicate;

/**
 * How much of a kind a collecting drone can give a Dust Tank (the owner's answer of 2026-12-21, row n1221b-drone-tank-link): a
 * {@code DustSource} takes all or nothing, and says without changing anything whether it would ({@code simulate}), so the most that fits is
 * found by halving between nothing and all. Pure.
 */
public final class TankDelivery {
    /** Halvings: 24 bring a 50-dust tank down to a few millionths of a dust. */
    static final int STEPS = 24;

    private TankDelivery() {}

    /**
     * The most of {@code amount} that {@code fits} accepts, never more than {@code amount}, 0 when none does. {@code fits} must accept every
     * amount below one it accepts, as a tank with room does.
     */
    public static float mostThatFits(float amount, Predicate<Float> fits) {
        if (!(amount > 0f)) {
            return 0f;
        }
        if (fits.test(amount)) {
            return amount;
        }
        float low = 0f;
        float high = amount;
        for (int step = 0; step < STEPS; step++) {
            float middle = (low + high) / 2f;
            if (fits.test(middle)) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }
}
