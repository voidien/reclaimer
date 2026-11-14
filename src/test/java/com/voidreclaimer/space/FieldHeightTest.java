package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.Config;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** Where a wreck or a black hole lies up and down ({@link FieldHeight}). */
class FieldHeightTest {
    private static final int FLOOR = -2032 + FieldHeight.MARGIN;
    private static final int CEILING = 2031 - FieldHeight.MARGIN;

    @Test
    void aRangeThatFitsDrawsExactlyAsBefore() {
        for (long seed = 0; seed < 200; seed++) {
            RandomSource now = RandomSource.create(seed);
            RandomSource before = RandomSource.create(seed);
            int y = FieldHeight.pick(now, 64, 160, FLOOR, CEILING);
            assertEquals(64 + before.nextInt(2 * 160 + 1) - 160, y, "seed " + seed);
            assertEquals(before.nextLong(), now.nextLong(), "the next draw moved, seed " + seed);
        }
    }

    @Test
    void aRangeThatMeetsTheLimitsStaysInside() {
        RandomSource random = RandomSource.create(7L);
        for (int i = 0; i < 5_000; i++) {
            int y = FieldHeight.pick(random, 1_990, 500, FLOOR, CEILING);
            assertTrue(y >= 1_490 && y <= CEILING, "y " + y);
        }
    }

    @Test
    void aSpawnPastTheLimitsTakesTheNearestLimitAndOneDraw() {
        RandomSource now = RandomSource.create(3L);
        RandomSource before = RandomSource.create(3L);
        assertEquals(CEILING, FieldHeight.pick(now, 3_000, 10, FLOOR, CEILING));
        before.nextInt(1);
        assertEquals(before.nextLong(), now.nextLong());
    }

    /** The owner's answer of 2026-11-13: black holes and wrecks anywhere in deep space's height, by default. */
    @Test
    void theDefaultsReachAllOfDeepSpace() {
        for (int range : new int[] {Config.BLACK_HOLE_HEIGHT_RANGE.getDefault(), Config.RELIC_HEIGHT_RANGE.getDefault()}) {
            RandomSource random = RandomSource.create(11L);
            int low = Integer.MAX_VALUE;
            int high = Integer.MIN_VALUE;
            for (int i = 0; i < 20_000; i++) {
                int y = FieldHeight.pick(random, Config.SPAWN_Y.getDefault(), range, FLOOR, CEILING);
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
            assertTrue(low < FLOOR + 50 && high > CEILING - 50, "range " + range + " reached only " + low + " to " + high);
        }
    }
}
