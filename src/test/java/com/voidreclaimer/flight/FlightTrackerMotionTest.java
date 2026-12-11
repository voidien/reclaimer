package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * {@link FlightTracker#motion()} is an average over the last few ticks, and {@link FlightTracker#motionMiddle()} the place it belongs to: on a
 * circle the pair reads no speed toward or away from the middle, where the average paired with the place now reads the curve's turn as one
 * (the Cortex's {@code getOrbit()} read a perfect circle as one with a closest pass 2 blocks in, orbit-cc's review).
 */
class FlightTrackerMotionTest {
    private static final double RADIUS = 16, TURN = 0.05;

    private static Vec3 onCircle(int tick) {
        return new Vec3(RADIUS * Math.cos(tick * TURN), 80, RADIUS * Math.sin(tick * TURN));
    }

    @Test
    void theAverageSpeedIsPairedWithTheMiddleOfItsTicks() {
        FlightTracker tracker = new FlightTracker();
        assertNull(tracker.motionMiddle());
        for (int tick = 0; tick < 9; tick++) {
            tracker.saw(onCircle(tick));
        }
        Vec3 motion = tracker.motion();
        Vec3 middle = tracker.motionMiddle();
        Vec3 out = new Vec3(middle.x, 0, middle.z).normalize();
        Vec3 now = onCircle(8);
        Vec3 outNow = new Vec3(now.x, 0, now.z).normalize();
        assertEquals(0.0, motion.dot(out), 1e-9);
        assertTrue(Math.abs(motion.dot(outNow)) > 0.01, "the place now reads a speed out of " + motion.dot(outNow));
        // The last five ticks seen, four steps: the chord over them, a step at a time.
        assertEquals(RADIUS * Math.sin(2 * TURN) / 2, motion.length(), 1e-9);
    }
}
