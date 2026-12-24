package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** {@link ShipMotion#read}, what {@code debug frame} prints: the same reading {@code speedAt} gives, taken apart (n1130y-debug-frame). */
class ShipMotionReadingTest {
    private static final Vec3 POINT = new Vec3(1.0, 2.0, 3.0);

    private static Pose3d at(double x) {
        return new Pose3d(new Vector3d(x, 0.0, 0.0), new Quaterniond(), new Vector3d(), new Vector3d(1.0, 1.0, 1.0));
    }

    /** Poses of a ship at {@code x(t)} for ticks 100..100+count-1. */
    private static List<ShipMotion.Seen> poses(int count, java.util.function.LongToDoubleFunction x) {
        List<ShipMotion.Seen> seen = new ArrayList<>();
        for (long t = 0; t < count; t++) {
            seen.add(new ShipMotion.Seen(100L + t, at(x.applyAsDouble(t))));
        }
        return seen;
    }

    @Test
    void aSteadyShipReadsItsAverageWithNoShare() {
        ShipMotion.Reading reading = ShipMotion.read(poses(30, t -> 0.3 * t + (t % 2 == 0 ? 0.02 : 0.0)), 129L, POINT);
        assertEquals(21, reading.poses(), "the window of 20 ticks holds 21 poses");
        assertEquals(20L, reading.span());
        assertEquals(0.3, reading.average().x, 1e-9);
        assertEquals(0.3, reading.read().x, 1e-9);
        assertNotNull(reading.fit());
        assertEquals(0.0, reading.share().x, 1e-9, "a steady ship that jitters stands nowhere near clear: none of the fit is taken");
        assertEquals(0.32, reading.fastest(), 1e-9);
    }

    @Test
    void aShipSpeedingUpReadsTheFitWholeAndTheAverageLagsHalfAWindow() {
        double a = 0.01;
        ShipMotion.Reading reading = ShipMotion.read(poses(30, t -> 0.5 * a * t * t), 129L, POINT);
        assertEquals(1.0, reading.share().x, 1e-9, "steady speeding up is taken whole");
        // The plain average is the speed half a window ago: at tick 29 the speed is 0.29 (a step's 0.285), half a window back 0.19.
        assertEquals(a * 19.0, reading.average().x, 1e-9);
        assertEquals(a * 28.5, reading.read().x, 1e-9, "the fit held to the window's last step");
        assertEquals(reading.read().x, reading.fit().x, 1e-9);
    }

    private static double lately(java.util.function.LongToDoubleFunction x) {
        return ShipMotion.secondFastest(poses(30, x), POINT, new Vec3(1.0, 0.0, 0.0), 129L, 7);
    }

    /** What a hull is taken to go at after a hitch ({@code ThrusterFlight.hullSpeed}). */
    @Test
    void aTickMissedAndMadeUpInTheNextDoesNotReadAsTwiceTheSpeed() {
        assertEquals(0.4, lately(t -> 0.4 * t), 1e-9);
        assertEquals(0.4, lately(t -> 0.4 * (t == 27 ? 26 : t)), 1e-9, "still at tick 27, twice as far at 28");
        assertEquals(0.4, lately(t -> 0.4 * Math.min(t, 25)), 1e-9, "still for four ticks: what it did before them counts");
        assertEquals(0.0, lately(t -> 0.4 * Math.min(t, 22)), 1e-9, "still for all seven: it stopped");
    }

    @Test
    void readingMatchesWhatFlightReads() {
        double a = 0.004;
        List<ShipMotion.Seen> seen = poses(25, t -> 0.2 * t + 0.5 * a * t * t + (t % 3 == 0 ? 0.01 : 0.0));
        ShipMotion motion = new ShipMotion();
        Fixed ship = new Fixed(seen.get(seen.size() - 1).pose());
        for (ShipMotion.Seen one : seen.subList(0, seen.size() - 1)) {
            motion.see(new Fixed(one.pose()), one.tick());
        }
        Vec3 flight = motion.steadyPerTick(ship, 124L, POINT);
        ShipMotion.Reading reading = ShipMotion.read(seen, 124L, POINT);
        assertEquals(flight.x, reading.read().x, 1e-9);
        assertEquals(flight.y, reading.read().y, 1e-9);
        assertEquals(flight.z, reading.read().z, 1e-9);
    }

    @Test
    void tooFewPosesHaveNoFit() {
        ShipMotion.Reading reading = ShipMotion.read(poses(10, t -> 0.5 * t), 109L, POINT);
        assertNull(reading.fit());
        assertEquals(0.5, reading.read().x, 1e-9);
        assertEquals(10, reading.poses());
        assertEquals(0, ShipMotion.read(poses(1, t -> 0.0), 100L, POINT).span());
    }

    /** A ship that stays at one pose: for feeding {@link ShipMotion#see} its history one pose at a time. */
    private record Fixed(Pose3d pose) implements dev.ryanhcode.sable.companion.SubLevelAccess {
        private static final java.util.UUID ID = new java.util.UUID(1L, 2L);

        @Override
        public dev.ryanhcode.sable.companion.math.Pose3dc logicalPose() {
            return pose;
        }

        @Override
        public dev.ryanhcode.sable.companion.math.Pose3dc lastPose() {
            return pose;
        }

        @Override
        public dev.ryanhcode.sable.companion.math.BoundingBox3dc boundingBox() {
            return null;
        }

        @Override
        public java.util.UUID getUniqueId() {
            return ID;
        }

        @Override
        public String getName() {
            return "fixed";
        }
    }
}
