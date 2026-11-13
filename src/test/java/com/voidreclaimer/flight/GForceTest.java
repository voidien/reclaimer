package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GForceTest {
    private static final Vec3 ONE_G_DOWN = new Vec3(0.0, -GForce.G, 0.0);

    @Test
    void aBodyHeldStillOnADeckUnderFullGravityFeelsOneG() {
        assertEquals(1.0, GForce.reading(Vec3.ZERO, Vec3.ZERO, ONE_G_DOWN), 1e-9);
    }

    @Test
    void aBodyFallingWithTheFieldFeelsNothing() {
        Vec3 before = new Vec3(0.0, -0.3, 0.0);
        assertEquals(0.0, GForce.reading(before, before.add(ONE_G_DOWN), ONE_G_DOWN), 1e-9);
    }

    @Test
    void aFieldPullsAnyWayAndEachAxisCounts() {
        // A Gravity Generator's field can pull sideways or at a slant: falling with it reads nothing, held against it reads its strength.
        for (Vec3 pull : new Vec3[] {new Vec3(GForce.G, 0.0, 0.0), new Vec3(0.0, 0.0, -GForce.G), new Vec3(0.6, 0.0, 0.8).scale(GForce.G)}) {
            Vec3 before = new Vec3(0.1, 0.2, -0.3);
            assertEquals(0.0, GForce.reading(before, before.add(pull), pull), 1e-9, "falling along " + pull);
            assertEquals(1.0, GForce.reading(before, before, pull), 1e-9, "held against " + pull);
        }
    }

    @Test
    void driftingInZeroGFeelsNothingAndThrustReadsAsItsAcceleration() {
        Vec3 drift = new Vec3(0.4, 0.0, -0.2);
        assertEquals(0.0, GForce.reading(drift, drift, Vec3.ZERO), 1e-9);
        // The starter drone's thrust, 0.03 blocks a tick squared, is under half a g.
        assertEquals(0.375, GForce.reading(Vec3.ZERO, new Vec3(0.03, 0.0, 0.0), Vec3.ZERO), 1e-9);
        // Braking reads the same as speeding up: the sign of the change is not the size of it.
        assertEquals(0.375, GForce.reading(new Vec3(0.03, 0.0, 0.0), Vec3.ZERO, Vec3.ZERO), 1e-9);
    }

    @Test
    void aCrashAtFiveBlocksASecondReadsAboutSixtyG() {
        double fivePerSecond = 5.0 / 20.0;
        assertEquals(62.5, GForce.impact(fivePerSecond), 1e-9);
        assertEquals(0.0, GForce.impact(0.0));
        assertEquals(0.0, GForce.impact(-1.0));
        assertEquals(fivePerSecond, GForce.speedForImpact(GForce.impact(fivePerSecond)), 1e-12);
        // The owner's 30 g at once is a hit at 2.4 blocks a second.
        assertEquals(2.4, GForce.speedForImpact(30.0) * 20.0, 1e-9);
    }

    @Test
    void theLoadBuildsUpAndCoolsDownLikeHeat() {
        double rise = GForce.share(2.0);
        double fall = GForce.share(3.0);
        double load = 0.0;
        for (int tick = 0; tick < 40; tick++) {
            load = GForce.load(load, 12.0, rise, fall);
        }
        // About two thirds of the way to a steady reading in the rise time.
        assertEquals(12.0 * (1.0 - Math.exp(-1.0)), load, 1e-6);
        double peak = load;
        load = GForce.load(load, 0.0, rise, fall);
        assertTrue(load < peak && load > peak * (1.0 - rise), "it cools by the fall share, slower than it rose");
        assertEquals(peak * (1.0 - fall), load, 1e-9);
    }

    @Test
    void aShortBurstPassesButAHeldPullGoesOver() {
        double rise = GForce.share(2.0);
        double fall = GForce.share(3.0);
        double load = 0.0;
        // Five ticks at 25 g, a hard turn: well under the 10 g held limit afterwards.
        for (int tick = 0; tick < 5; tick++) {
            load = GForce.load(load, 25.0, rise, fall);
        }
        assertTrue(load < 4.0, "a burst stays under the held limit: " + load);
        // 11 g held goes over 10 g in the end; 9 g never does.
        double held = 0.0;
        double under = 0.0;
        for (int tick = 0; tick < 20 * 60; tick++) {
            held = GForce.load(held, 11.0, rise, fall);
            under = GForce.load(under, 9.0, rise, fall);
        }
        assertTrue(held > 10.0, "held at 11 g: " + held);
        assertTrue(under < 10.0, "held at 9 g: " + under);
    }

    @Test
    void ticksToReachMatchesTheLoadStepByStep() {
        double rise = GForce.share(2.0);
        for (double reading : new double[] {10.5, 11.0, 15.0, 20.0, 40.0}) {
            double ticks = GForce.ticksToReach(reading, 10.0, rise);
            double load = 0.0;
            int steps = 0;
            while (load < 10.0) {
                load = GForce.load(load, reading, rise, 0.0);
                steps++;
            }
            assertEquals(steps, ticks, 1e-9, "at " + reading + " g");
        }
        assertEquals(Double.POSITIVE_INFINITY, GForce.ticksToReach(10.0, 10.0, rise));
        assertEquals(Double.POSITIVE_INFINITY, GForce.ticksToReach(9.0, 10.0, rise));
        assertEquals(1.0, GForce.ticksToReach(12.0, 10.0, 1.0));
        assertEquals(Double.POSITIVE_INFINITY, GForce.ticksToReach(12.0, 10.0, 0.0));
    }

    @Test
    void aBadReadingLeavesTheLoadAlone() {
        double rise = GForce.share(2.0);
        assertEquals(4.0, GForce.load(4.0, Double.NaN, rise, rise));
        assertEquals(4.0, GForce.load(4.0, Double.POSITIVE_INFINITY, rise, rise));
        assertEquals(4.0, GForce.load(4.0, -1.0, rise, rise));
    }

    @Test
    void aZeroTimeClosesTheGapAtOnce() {
        assertEquals(1.0, GForce.share(0.0));
        assertEquals(7.0, GForce.load(2.0, 7.0, GForce.share(0.0), 0.5));
    }

    @Test
    void overIsTheShareAboveTheLimit() {
        assertEquals(0.0, GForce.over(9.0, 10.0));
        assertEquals(0.0, GForce.over(10.0, 10.0));
        assertEquals(1.0, GForce.over(20.0, 10.0), 1e-12);
        assertEquals(0.0, GForce.over(50.0, 0.0), "a limit of 0 is off");
    }
}
