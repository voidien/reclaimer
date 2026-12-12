package com.voidreclaimer.flight;

import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.OrbitPlot;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rock-orbit lever A (the owner's pick of 2026-12-11): in a big rock's natural gravity a flying body's top speed rises to the speed of a
 * circle round the rock where it is ({@link FlightPhysics#rockTop}, {@link Handling#top}), so a Drone can go round a giant's outer band.
 * The laps fly a body through the real {@link FlightPhysics#step} as {@code ThrusterFlight.step} does it there: the rock's pull reaches a
 * flying body only as its weight (the field's pull times {@code hoverWeightFactor}, 0.12), along the pull, dampener off, no thrust (the
 * rock-orbit spike's harness, 2026-12-11).
 */
class RockOrbitTopTest {
    private static final double WEIGHT_FACTOR = 0.12;
    private static final double TPS = FlightStats.TICKS_PER_SECOND;
    /** The default natural gravity, 0.2 g, as a flying body feels it, blocks a tick squared. */
    private static final double FELT = 0.2 * GravityField.NORMAL * WEIGHT_FACTOR;
    /** A starter-like Drone: 10 b/s top, thrust over mass 0.015 b/t². */
    private static final double DRONE_TOP = 10.0 / TPS;

    record Lap(double minR, double maxR, boolean closed) {
        /** A lap that went all the way round within 5% of its radius. */
        boolean holds(double r) {
            return closed && minR > 0.95 * r && maxR < 1.05 * r;
        }
    }

    /** One lap (or up to 20 minutes) at radius {@code r}, started at the circle's speed or the top, whichever is lower; {@code share} 0 is as before the lever. */
    static Lap lap(double r, double share) {
        double circle = Math.sqrt(FELT * r);
        Vec3 pos = new Vec3(r, 0, 0);
        Vec3 v = new Vec3(0, 0, Math.min(circle, FlightPhysics.rockTop(DRONE_TOP, FELT, r, share)));
        double minR = r;
        double maxR = r;
        double angle = 0.0;
        double lastAngle = 0.0;
        for (int ticks = 0; ticks < 20 * 60 * 20; ticks++) {
            FlightStats stats = new FlightStats(1.0, 0.015, 0.015, FlightPhysics.rockTop(DRONE_TOP, FELT, pos.length(), share));
            v = FlightPhysics.step(v, Vec3.ZERO, true, false, stats, FlightPhysics.CloudDrag.NONE, FELT, pos.normalize().scale(-1.0),
                    Vec3.ZERO, 0.0, Vec3.ZERO, 0.0, 0.0);
            pos = pos.add(v);
            double d = pos.length();
            minR = Math.min(minR, d);
            maxR = Math.max(maxR, d);
            double a = Math.atan2(pos.z, pos.x);
            double step = a - lastAngle;
            if (step < -Math.PI) {
                step += 2 * Math.PI;
            }
            angle += step;
            lastAngle = a;
            if (angle >= 2 * Math.PI) {
                return new Lap(minR, maxR, true);
            }
            if (d < 0.5 * r) {
                break;
            }
        }
        return new Lap(minR, maxR, false);
    }

    @Test
    void theTopRisesToTheCircleOnlyWhereTheCircleIsFaster() {
        // A large rock's reach, 60 blocks: the circle (6.8 b/s) is slower than a Drone's own top, which stays.
        assertEquals(DRONE_TOP, FlightPhysics.rockTop(DRONE_TOP, FELT, 60.0, 1.0), 1e-12);
        // A giant's outer band: the circle's speed, 11.3 b/s at 165 blocks and 15.1 at 297 (the spike's table).
        assertEquals(11.3, FlightPhysics.rockTop(DRONE_TOP, FELT, 165.0, 1.0) * TPS, 0.05);
        assertEquals(15.1, FlightPhysics.rockTop(DRONE_TOP, FELT, 297.0, 1.0) * TPS, 0.05);
        // The share scales the circle; at 0, with no pull or at the middle, the top is the body's own.
        assertEquals(1.5 * Math.sqrt(FELT * 297.0), FlightPhysics.rockTop(DRONE_TOP, FELT, 297.0, 1.5), 1e-12);
        assertEquals(DRONE_TOP, FlightPhysics.rockTop(DRONE_TOP, FELT, 297.0, 0.0), 1e-12);
        assertEquals(DRONE_TOP, FlightPhysics.rockTop(DRONE_TOP, 0.0, 297.0, 1.0), 1e-12);
        assertEquals(DRONE_TOP, FlightPhysics.rockTop(DRONE_TOP, FELT, 0.0, 1.0), 1e-12);
        // A faster body keeps its own top.
        assertEquals(1.0, FlightPhysics.rockTop(1.0, FELT, 297.0, 1.0), 1e-12);
    }

    @Test
    void handlingRaisesTheTopByTheRockAsFeltAndItsDistance() {
        Vec3 middle = new Vec3(100.0, 64.0, -40.0);
        // A rock as Handling.felt gives it: its pull in blocks a second squared, already times hoverWeightFactor.
        OrbitPlot.Rock rock = new OrbitPlot.Rock(middle, FELT * TPS * TPS, 200.0, 300.0);
        Vec3 at = middle.add(0.0, 0.0, 247.0);
        assertEquals(Math.sqrt(FELT * 247.0), Handling.top(DRONE_TOP, rock, at, 1.0), 1e-9);
        assertEquals(DRONE_TOP, Handling.top(DRONE_TOP, rock, middle.add(0.0, 60.0, 0.0), 1.0), 1e-12, "raised where the circle is slower");
        assertEquals(DRONE_TOP, Handling.top(DRONE_TOP, null, at, 1.0), 1e-12, "raised with no rock");
        assertEquals(DRONE_TOP, Handling.top(DRONE_TOP, rock, at, 0.0), 1e-12, "raised with the lever off");
    }

    @Test
    void aDroneHoldsALargeRocksCircleEitherWay() {
        for (double r : new double[]{40.0, 60.0, 120.0}) {
            assertTrue(lap(r, 0.0).holds(r), "a Drone could not hold a circle of " + r + " as before the lever");
            assertTrue(lap(r, 1.0).holds(r), "a Drone could not hold a circle of " + r + " with the lever");
        }
    }

    @Test
    void aDroneHoldsAGiantsOuterBandOnlyWithTheRaisedTop() {
        for (double r : new double[]{165.0, 247.0, 297.0}) {
            assertFalse(lap(r, 0.0).holds(r), "a Drone at its own top held a circle of " + r + ", so the lever is not needed there");
            assertTrue(lap(r, 1.0).holds(r), "with the raised top a Drone could not hold a circle of " + r);
            assertTrue(lap(r, 1.2).holds(r), "with the top raised to 1.2 times the circle a Drone could not hold a circle of " + r);
        }
    }

    /**
     * Past a field's edge a Drone drifting at 15 b/s eases off to its own 10, tick by tick as {@code Handling} does it (the carried raise
     * eases, then the step caps the body at its own top plus that): never a jolt of more than a fifth of the raise in a tick, still most of
     * the way up after the first, 95% gone at the ease's seconds, and all gone soon after (the owner's "almost cushioned").
     */
    @Test
    void pastAFieldsEdgeTheRaiseEasesOffCushioned() {
        double seconds = 0.75;
        double raise = 5.0 / TPS;
        Vec3 v = new Vec3(0.0, 0.0, DRONE_TOP + raise);
        double carried = raise;
        double last = v.length();
        for (int t = 1; t <= 40; t++) {
            carried = FlightPhysics.easedRaise(carried, seconds);
            v = FlightPhysics.step(v, Vec3.ZERO, true, false, new FlightStats(1.0, 0.015, 0.015, DRONE_TOP + carried));
            double drop = last - v.length();
            assertTrue(drop >= 0.0 && drop <= 0.2 * raise, "tick " + t + " dropped " + drop * TPS + " b/s of a 5 b/s raise");
            if (t == 1) {
                assertTrue(v.length() > DRONE_TOP + 0.75 * raise, "the first tick took the speed down to " + v.length() * TPS + " b/s");
            }
            if (t == (int) (seconds * TPS)) {
                assertEquals(DRONE_TOP + 0.05 * raise, v.length(), 1e-9, "at " + seconds + " s the speed is not 95% of the way down");
            }
            last = v.length();
        }
        assertEquals(DRONE_TOP, v.length(), 1e-12, "the raise never ran out");
        assertEquals(0.0, FlightPhysics.easedRaise(raise, 0.0), "at 0 seconds the raise did not go at once");
        assertEquals(0.0, FlightPhysics.easedRaise(0.0, seconds));
    }

    /** The speed check's window keeps the top the server gave each tick, and allows the highest still in it. */
    @Test
    void theTrackerKeepsTheHighestTopInItsWindow() {
        FlightTracker tracker = new FlightTracker();
        assertEquals(0.0, tracker.mostTop());
        tracker.record(Vec3.ZERO, 0.75, 3);
        tracker.record(Vec3.ZERO, 0.6, 3);
        tracker.record(Vec3.ZERO, 0.5, 3);
        assertEquals(0.75, tracker.mostTop(), 1e-12);
        tracker.record(Vec3.ZERO, 0.5, 3);
        assertEquals(0.6, tracker.mostTop(), 1e-12, "a top that left the window is still allowed");
        tracker.record(Vec3.ZERO, 3);
        assertEquals(0.5, tracker.mostTop(), 1e-12, "a position with no top noted counted as one");
        tracker.clear();
        assertEquals(0.0, tracker.mostTop());
    }

    /**
     * A flown drone's body goes no faster than the drone itself, in a rock's gravity too (the review of 2026-12-11): the raise is capped at
     * the drone's speed, and a body that is not a drone (an infinite cap) keeps it all.
     */
    @Test
    void aFlownDronesRaisedTopIsCappedAtTheDronesSpeed() {
        FlightStats own = new FlightStats(1.0, 0.015, 0.015, 5.0 / TPS);
        double raise = 11.6 / TPS;
        double drone = 7.0 / TPS;
        assertEquals(drone, Handling.raised(own, raise, drone).maxSpeed(), 1.0E-12, "a flown drone's raised top");
        assertEquals(own.maxSpeed() + raise, Handling.raised(own, raise, Double.POSITIVE_INFINITY).maxSpeed(), 1.0E-12, "a body's raised top");
        assertEquals(own, Handling.raised(own, 0.0, drone), "no raise");
    }

    /**
     * What Handling keeps for a player holds no level strongly: a client level holds its players, so a strong one would keep the weakly
     * keyed player, and the old level, alive after a dimension change (the review of 2026-12-11).
     */
    @Test
    void whatHandlingKeepsHoldsNoLevelStrongly() {
        for (java.lang.reflect.Field field : Handling.Kept.class.getDeclaredFields()) {
            assertFalse(net.minecraft.world.level.Level.class.isAssignableFrom(field.getType())
                    || net.minecraft.world.entity.Entity.class.isAssignableFrom(field.getType()), "Handling.Kept." + field.getName() + " holds a level or an entity");
        }
    }
}
