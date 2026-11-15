package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.FlightStats;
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

    @Test
    void noTickOfFlightReadsAboveWhatAClientMayReport() {
        // Every mix of speed, heading, keys, dampener, cloud, weight and wind one tick of flight can take, measured as the meter does it.
        FlightStats[] bodies = {new FlightStats(1.0, 0.05, 0.03, 1.0, 0.01, 0.02), new FlightStats(4.0, 2.0, 1.2, 3.0, 0.4, 0.8)};
        Vec3[] downs = {FlightPhysics.DOWN, new Vec3(1.0, 0.0, 0.0)};
        FlightPhysics.CloudDrag[] clouds = {FlightPhysics.CloudDrag.NONE, new FlightPhysics.CloudDrag(1.0, 0.04, 0.6)};
        Vec3[] winds = {Vec3.ZERO, new Vec3(0.5, 0.0, -0.5)};
        Vec3[] keys = {Vec3.ZERO, new Vec3(0.0, 0.0, 1.0), new Vec3(1.0, 0.0, 0.0), new Vec3(1.0, 1.0, 1.0)};
        double worst = 0.0;
        for (FlightStats stats : bodies) {
            for (double speed : new double[] {0.0, stats.maxSpeed() / 2.0, stats.maxSpeed()}) {
                for (Vec3 heading : new Vec3[] {new Vec3(0.0, 0.0, 1.0), new Vec3(0.0, 0.0, -1.0), new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, -1.0, 0.0)}) {
                    for (Vec3 key : keys) {
                        for (boolean dampener : new boolean[] {true, false}) {
                            for (FlightPhysics.CloudDrag cloud : clouds) {
                                for (double gravity : new double[] {0.0, GForce.G}) {
                                    for (double factor : new double[] {1.0, 2.0}) {
                                        for (Vec3 down : downs) {
                                            for (Vec3 wind : winds) {
                                                for (double side : new double[] {0.0, 1.0}) {
                                                    Vec3 before = heading.scale(speed);
                                                    double weight = gravity * factor;
                                                    Vec3 after = FlightPhysics.step(before, key, true, dampener, stats, cloud, weight, down, wind, side);
                                                    Vec3 pull = down.scale(gravity);
                                                    double read = GForce.reading(before, after, pull);
                                                    double most = GForce.mostReported(stats, gravity, weight, cloud.dragPerTick());
                                                    assertTrue(read <= most, "read " + read + " g over the bound " + most + " g");
                                                    worst = Math.max(worst, read / most);
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // The bound is not so loose that it holds nothing back: the hardest tick reads over half of it (0.6 on 2026-11-13).
        assertTrue(worst > 0.5, "the hardest tick read only " + worst + " of the bound");
    }

    @Test
    void theBoundAddsTheRoomAndFallsBackToItForABrokenBody() {
        FlightStats still = new FlightStats(1.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        assertEquals(GForce.REPORT_ROOM, GForce.mostReported(still, 0.0, 0.0, 0.0), 1e-12);
        assertEquals(GForce.REPORT_ROOM + 2.0, GForce.mostReported(still, GForce.G, GForce.G, 0.04), 1e-12);
        assertEquals(GForce.REPORT_ROOM, GForce.mostReported(new FlightStats(0.0, 1.0, 1.0, 1.0, 0.0, 0.0), 0.0, 0.0, 0.0), 1e-12);
        assertEquals(GForce.REPORT_ROOM, GForce.mostReported(still, Double.NaN, 0.0, 0.0), 1e-12);
    }

    @Test
    void aReportIsRoundedToTheStep() {
        assertEquals(1.0, GForce.reported(1.02), 1e-9);
        assertEquals(1.05, GForce.reported(1.03), 1e-9);
        assertEquals(0.0, GForce.reported(0.02), 1e-9);
        assertEquals(0.0, GForce.reported(-3.0), 1e-9);
        assertEquals(0.0, GForce.reported(Double.NaN), 1e-9);
        assertEquals(0.0, GForce.reported(Double.POSITIVE_INFINITY), 1e-9);
    }

    @Test
    void aReportGoesOnAChangeAndOnceASecondWhileNotZero() {
        assertTrue(GForce.reportDue(1.05, 1.0, 1), "a change of one step is sent at once");
        assertFalse(GForce.reportDue(1.0, 1.0, 1), "the same reading is not sent again the next tick");
        assertFalse(GForce.reportDue(1.0, 1.0, GForce.REPORT_AGAIN_TICKS - 1));
        assertTrue(GForce.reportDue(1.0, 1.0, GForce.REPORT_AGAIN_TICKS), "a steady reading is sent again after a second");
        assertFalse(GForce.reportDue(0.0, 0.0, GForce.REPORT_AGAIN_TICKS * 10), "nothing to say is never said again");
        assertTrue(GForce.reportDue(0.0, 2.0, 1), "a drop to 0 is sent");
    }

    @Test
    void theHudIsToldToATenthOfAG() {
        assertEquals(6.2, GForce.shown(6.23), 1e-9);
        assertEquals(6.3, GForce.shown(6.26), 1e-9);
        assertEquals(31.0, GForce.shown(30.97), 1e-9);
        assertEquals(0.0, GForce.shown(0.04), 1e-9, "under half a step shows as nothing");
        assertEquals(0.0, GForce.shown(-3.0));
        assertEquals(0.0, GForce.shown(Double.NaN));
        assertEquals(0.0, GForce.shown(Double.POSITIVE_INFINITY));
    }
}
