package com.voidreclaimer.relic;

import java.util.List;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;

/**
 * Which design lies at a spot, pure. Each design draws its own lot from the spot and its own name, and the best lot wins, with weight tilting the draw.
 * So a pack adding a design takes only its fair share of spots and leaves the rest as they were: a wreck half generated before the pack came finishes
 * as itself, which a roll down a list would not.
 */
public final class RelicPick {
    private static final long MIX = 0x9E3779B97F4A7C15L;
    private static final int LOW_BITS = 11;
    private static final double RANGE = 1L << (Long.SIZE - LOW_BITS);

    private RelicPick() {}

    /** The winner among {@code options} at {@code seed}, or null with none. */
    @Nullable
    public static <T> T pick(long seed, List<T> options, ToIntFunction<T> name, ToIntFunction<T> weight) {
        T best = null;
        double bestScore = Double.MAX_VALUE;
        for (T option : options) {
            double score = -Math.log(unit(seed, name.applyAsInt(option))) / weight.applyAsInt(option);
            if (score < bestScore) {
                best = option;
                bestScore = score;
            }
        }
        return best;
    }

    /** A number above 0 and up to 1 that depends on both, however close two seeds or names are. */
    private static double unit(long seed, int name) {
        long mixed = (seed ^ name) * MIX;
        mixed ^= mixed >>> 32;
        mixed *= MIX;
        return ((mixed >>> LOW_BITS) + 1L) / RANGE;
    }
}
