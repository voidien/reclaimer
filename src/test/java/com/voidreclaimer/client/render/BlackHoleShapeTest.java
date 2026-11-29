package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The black hole look's pure shape: the disk's swirl keeps moving however old the world is. */
class BlackHoleShapeTest {
    private static final long HOUR = 20L * 60 * 60;

    /** The spread of the swirl at one place over one second from {@code seconds}, sampled each tick. */
    private static float spread(float angle, float share, double seconds) {
        float least = Float.MAX_VALUE, most = -Float.MAX_VALUE;
        for (int tick = 0; tick <= 20; tick++) {
            float swirl = BlackHoleShape.swirl(angle, share, seconds + tick / 20.0);
            least = Math.min(least, swirl);
            most = Math.max(most, swirl);
        }
        return most - least;
    }

    @Test
    void theSwirlMovesInAYoungWorldAndAfterAHundredHours() {
        for (long hours : new long[] {0, 1, 7, 100, 10_000}) {
            double seconds = BlackHoleShape.seconds(hours * HOUR, 0f);
            for (float share : new float[] {0f, 0.5f, 1f}) {
                assertTrue(spread(1.3f, share, seconds) > 0.2f, "after " + hours + " h, at " + share + " of the way out, the swirl moved "
                        + spread(1.3f, share, seconds));
            }
        }
    }

    @Test
    void theSwirlStaysBetweenItsDimmestAndFull() {
        for (int step = 0; step < 2000; step++) {
            float swirl = BlackHoleShape.swirl(step * 0.37f, (step % 11) / 10f, step * 1234.567);
            assertTrue(swirl >= 0.44f - 1e-6f && swirl <= 1f + 1e-6f, "swirl " + swirl);
        }
    }

    @Test
    void theSecondsKeepTheTicksFractionInAnOldWorld() {
        long old = 1000 * HOUR;
        assertEquals(0.025, BlackHoleShape.seconds(old, 0.5f) - BlackHoleShape.seconds(old, 0f), 1e-9);
        assertEquals(old / 20.0, BlackHoleShape.seconds(old, 0f), 1e-9);
    }
}
