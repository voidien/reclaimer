package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ShipMotionTest {
    private static final Vec3 POINT = new Vec3(1.0, 2.0, 3.0);

    private static final class Ship implements SubLevelAccess {
        private final UUID id = UUID.randomUUID();
        private Pose3d now = at(0.0);
        private Pose3d last = at(0.0);

        void moveTo(double x) {
            last = now;
            now = at(x);
        }

        private static Pose3d at(double x) {
            return new Pose3d(new Vector3d(x, 0.0, 0.0), new Quaterniond(), new Vector3d(), new Vector3d(1.0, 1.0, 1.0));
        }

        @Override
        public Pose3dc logicalPose() {
            return now;
        }

        @Override
        public Pose3dc lastPose() {
            return last;
        }

        @Override
        public BoundingBox3dc boundingBox() {
            return null;
        }

        @Override
        public UUID getUniqueId() {
            return id;
        }

        @Override
        public String getName() {
            return "test";
        }
    }

    @Test
    void aShipNewlyNearGoesByItsLastTick() {
        Ship ship = new Ship();
        ship.moveTo(0.3);
        assertEquals(0.3, new ShipMotion().perTick(ship, 100L, POINT).x, 1e-9);
    }

    @Test
    void oneBadTickHardlyMovesTheAverage() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double[] steps = {0.2, 0.2, 0.2, 0.2, 0.0, 0.4};
        double x = 0.0;
        double seen = 0.0;
        motion.perTick(ship, 100L, POINT);
        for (int i = 0; i < steps.length; i++) {
            x += steps[i];
            ship.moveTo(x);
            seen = motion.perTick(ship, 101L + i, POINT).x;
            if (i >= 4) {
                assertEquals(0.2, seen, 0.05, "a stalled tick and its catch-up at tick " + i);
            }
        }
        assertEquals(0.2, seen, 1e-9);
    }

    /** A client's pose can stand still for the tick a body touches. A ship watched from afar still has its average then. */
    @Test
    void aShipWatchedFromAfarKeepsItsSpeedAtTheFirstTouch() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double x = 0.0;
        for (long tick = 100L; tick < 110L; tick++) {
            motion.see(ship, tick);
            x += 0.2;
            ship.moveTo(x);
        }
        ship.moveTo(x);
        assertEquals(0.2, motion.perTick(ship, 110L, POINT).x, 1e-9);
    }

    @Test
    void itForgetsWhatIsOlderThanItsWindow() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        motion.perTick(ship, 100L, POINT);
        ship.moveTo(50.0);
        ship.moveTo(50.2);
        assertEquals(0.2, motion.perTick(ship, 500L, POINT).x, 1e-9, "a ship seen long ago starts again");
    }

    /** A ship that has gone, or is far from every body, is dropped once its poses are older than anything reads (i055). */
    @Test
    void aShipNotSeenForTheWindowIsForgotten() {
        Ship gone = new Ship();
        Ship near = new Ship();
        ShipMotion motion = new ShipMotion();
        motion.see(gone, 100L);
        motion.see(near, 100L);
        for (long tick = 101L; tick <= 120L; tick++) {
            motion.see(near, tick);
            motion.forget(tick);
        }
        assertEquals(2, motion.kept(), "a ship seen 20 ticks ago is still inside the window");
        motion.see(near, 121L);
        motion.forget(121L);
        assertEquals(1, motion.kept());
        near.moveTo(0.2);
        assertEquals(0.2 / 5, motion.perTick(near, 122L, POINT).x, 1e-9, "the ship still near keeps its history");
    }

    /** Poses from a world left in this session, whose game time was ahead of this one's, go at once. */
    @Test
    void aShipSeenInAnotherWorldsFutureIsForgotten() {
        ShipMotion motion = new ShipMotion();
        motion.see(new Ship(), 5_000L);
        motion.forget(100L);
        assertEquals(0, motion.kept());
    }

    /**
     * A ship moved 600 blocks in one step (a jump, a catch-up) reads its speed as before the move, not the move spread over the window
     * (known issue ship-move-frame-spike: a 600-block move read about 120 blocks a tick over five ticks).
     */
    @Test
    void aShipMovedInOneStepKeepsItsSpeed() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double x = 0.0;
        for (long tick = 100L; tick < 120L; tick++) {
            x += 0.5;
            ship.moveTo(x);
            motion.see(ship, tick);
        }
        x += 600.5;
        ship.moveTo(x);
        assertEquals(0.5, motion.perTick(ship, 120L, POINT).x, 1e-9);
        x += 0.5;
        ship.moveTo(x);
        assertEquals(0.5, motion.perTick(ship, 121L, POINT).x, 1e-9);
    }

    /**
     * A ship speeding up by a hundredth of a block a tick, every tick, as one a black hole pulls does, reads its speed now from the long
     * window (known issue L154): the plain average over 20 ticks read 0.105, its speed 10 ticks before, and a body floating inside with
     * the dampener on drifted toward a wall at that difference. Sable's way of moving, speed first and then the place, is kept.
     */
    @Test
    void aShipSpeedingUpReadsItsSpeedNow() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double speed = 0.0;
        double x = 0.0;
        double seen = 0.0;
        for (long tick = 100L; tick <= 120L; tick++) {
            if (tick > 100L) {
                speed += 0.01;
                x += speed;
                ship.moveTo(x);
            }
            seen = motion.steadyPerTick(ship, tick, POINT).x;
        }
        assertEquals(0.2, speed, 1e-9);
        assertEquals(speed, seen, 0.01, "the speed after 20 ticks of speeding up; the plain average read " + x / 20);
    }

    /** A ship at a steady speed reads it exactly, from the tick it is first seen, while the window fills and after: as before the fit. */
    @Test
    void aShipAtASteadySpeedReadsAsBefore() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double x = 0.0;
        for (long tick = 100L; tick <= 130L; tick++) {
            x += 0.2;
            ship.moveTo(x);
            assertEquals(0.2, motion.steadyPerTick(ship, tick, POINT).x, 1e-9, "at tick " + tick);
        }
    }

    /**
     * One stalled pose in the long window, and the catch-up after it, moves the reading by under 0.015 of a block a tick at any tick
     * while it crosses the window (a fit puts 0.07 of a pose's error into the reading at most; the plain average 0.05), and by nothing
     * once it has left.
     */
    @Test
    void oneBadTickHardlyMovesTheFrameSpeed() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double seen = 0.0;
        for (long tick = 100L; tick <= 160L; tick++) {
            double x = 0.2 * (tick - 100L);
            ship.moveTo(tick == 130L ? x - 0.2 : x);
            seen = motion.steadyPerTick(ship, tick, POINT).x;
            if (tick >= 130L) {
                assertEquals(0.2, seen, 0.015, "the stalled pose of tick 130, at tick " + tick);
            }
        }
        assertEquals(0.2, seen, 1e-9);
    }

    /**
     * A ship speeding up and moved 600 blocks in one step keeps its speed in the long window too. The move is taken out by the plain
     * average's speed ({@code movedBy}), which lags the speeding up by 10 ticks, so the fit reads up to about 0.015 low for a few ticks.
     */
    @Test
    void aShipSpeedingUpMovedInOneStepKeepsItsSpeed() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double speed = 0.0;
        double x = 0.0;
        for (long tick = 100L; tick <= 130L; tick++) {
            if (tick > 100L) {
                speed += 0.01;
                x += speed + (tick == 121L ? 600.0 : 0.0);
                ship.moveTo(x);
            }
            double seen = motion.steadyPerTick(ship, tick, POINT).x;
            if (tick >= 120L) {
                assertEquals(speed, seen, 0.02, "at tick " + tick);
            }
        }
    }

    /** Whatever the times, gaps and all, the fit's weights read a shift as nothing, a steady speed as itself and steady speeding up as nothing. */
    @Test
    void theFitsWeightsLeaveNothingOfSpeedingUp() {
        double[] times = {-20, -17, -16, -11, -9, -8, -7, -3, -2, -1, 0};
        double[] weights = ShipMotion.fitWeights(times);
        double sum = 0.0;
        double byTime = 0.0;
        double bySquare = 0.0;
        for (int i = 0; i < times.length; i++) {
            sum += weights[i];
            byTime += weights[i] * times[i];
            bySquare += weights[i] * times[i] * times[i];
        }
        assertEquals(0.0, sum, 1e-12);
        assertEquals(1.0, byTime, 1e-12);
        assertEquals(0.0, bySquare, 1e-12);
        assertEquals(null, ShipMotion.fitWeights(new double[] {-1, -1, 0, 0}), "two different times fix no curve");
    }

    /** A ship flying fast, 10 blocks a tick, is flying, not moved: its history is kept as it is. */
    @Test
    void aFastShipIsNotTakenForAMove() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double x = 0.0;
        for (long tick = 100L; tick < 110L; tick++) {
            x += tick < 105L ? 2.0 : 10.0;
            ship.moveTo(x);
            motion.see(ship, tick);
        }
        assertEquals((10.0 * 5) / 5, motion.perTick(ship, 109L, POINT).x, 1e-9);
        assertEquals(null, ShipMotion.movedBy(java.util.List.copyOf(motion.see(ship, 109L)).subList(0, 9), 109L, ship.now));
    }
}
