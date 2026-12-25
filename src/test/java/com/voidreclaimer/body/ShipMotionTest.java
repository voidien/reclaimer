package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /** A ship a client has only just been sent goes from there to where it is in its first tick (23 b/s read of a ship at 5, 2026-12-24). */
    @Test
    void aShipJustSentHasNoSpeedUntilItIsSeenToMove() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        motion.added(ship, 98L);
        ship.moveTo(1.17);
        assertEquals(0.0, motion.perTick(ship, 100L, POINT).x, 1e-9, "its first tick is where it was sent");
        assertEquals(0.0, motion.steadyPerTick(ship, 100L, POINT).x, 1e-9, "the frame's reading too");
        ship.moveTo(1.17 + 0.25);
        assertEquals(0.25, motion.steadyPerTick(ship, 101L, POINT).x, 1e-9, "seen twice, it reads what it did");
    }

    /** One this side has had for a while and only now comes near still goes by its last tick. */
    @Test
    void aShipHadForAWhileGoesByItsLastTick() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        motion.added(ship, 100L - ShipMotion.FRESH_TICKS - 1L);
        ship.moveTo(0.3);
        assertEquals(0.3, motion.steadyPerTick(ship, 100L, POINT).x, 1e-9);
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
        // Exactly: the fit alone read 0.205, half a tick's speeding up over the last step, which a ship Sable moves goes at now.
        assertEquals(speed, seen, 1e-9, "the speed after 20 ticks of speeding up; the plain average read " + x / 20);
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

    /**
     * Whatever the times, gaps and all, the fit's speed weights read a shift as nothing, a steady speed as itself and steady speeding up
     * as nothing, and its curve weights read steady speeding up (c t²) as itself and nothing else.
     */
    @Test
    void theFitsWeightsLeaveNothingOfSpeedingUp() {
        double[] times = {-20, -17, -16, -11, -9, -8, -7, -3, -2, -1, 0};
        ShipMotion.Fit fit = ShipMotion.fit(times);
        double[][] sums = new double[3][3];
        for (int i = 0; i < times.length; i++) {
            for (int power = 0; power < 3; power++) {
                double t = Math.pow(times[i], power);
                sums[0][power] += fit.start()[i] * t;
                sums[1][power] += fit.speed()[i] * t;
                sums[2][power] += fit.curve()[i] * t;
            }
        }
        for (int number = 0; number < 3; number++) {
            for (int power = 0; power < 3; power++) {
                assertEquals(number == power ? 1.0 : 0.0, sums[number][power], 1e-12, "number " + number + " against t to the " + power);
            }
        }
        assertEquals(null, ShipMotion.fit(new double[] {-1, -1, 0, 0}), "two different times fix no curve");
    }

    /**
     * A ship going 0.2 a tick that stops dead never reads as going backwards: a fit of a smooth curve read about -0.1 some 8 to 19 ticks
     * after (a crew member who took off then flew backwards while the hull stood still), and the reading is held within the window's own
     * steps. Once the stop has filled the window it reads nothing at all.
     */
    @Test
    void aDeadStopNeverReadsBackwards() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        for (long tick = 100L; tick <= 170L; tick++) {
            ship.moveTo(0.2 * (Math.min(tick, 130L) - 100L));
            double seen = motion.steadyPerTick(ship, tick, POINT).x;
            assertTrue(seen >= -1e-9 && seen <= 0.2 + 1e-9, "at tick " + tick + ", 0.2 a tick until 130 and then nothing: " + seen);
            if (tick > 150L) {
                assertEquals(0.0, seen, 1e-9, "at tick " + tick);
            }
        }
    }

    /** A ship that sets off at 0.2 a tick all at once never reads faster than that: a fit of a smooth curve read up to 0.3. */
    @Test
    void aSuddenStartNeverReadsOverItsSpeed() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        for (long tick = 100L; tick <= 170L; tick++) {
            ship.moveTo(0.2 * Math.max(0L, tick - 130L));
            double seen = motion.steadyPerTick(ship, tick, POINT).x;
            assertTrue(seen >= -1e-9 && seen <= 0.2 + 1e-9, "at tick " + tick + ", nothing until 130 and then 0.2 a tick: " + seen);
        }
    }

    /**
     * A ship a client shows at 3 blocks a tick (60 a second) whose pose slips a whole tick's travel ahead, or back, and stays there, or
     * stalls for a tick and catches up, reads no worse than the plain average at every tick: the window was made 20 ticks long to read
     * such a slip as 3 blocks a second, and a fit alone read it as up to 11.
     */
    @Test
    void aClientsSlipReadsNoWorseThanThePlainAverage() {
        for (double slip : new double[] {3.0, -3.0}) {
            for (boolean stays : new boolean[] {true, false}) {
                Ship ship = new Ship();
                ShipMotion motion = new ShipMotion();
                double[] places = new double[71];
                for (int i = 0; i <= 70; i++) {
                    long tick = 100L + i;
                    places[i] = 3.0 * i + (i == 30 || stays && i > 30 ? slip : 0.0);
                    ship.moveTo(places[i]);
                    double seen = motion.steadyPerTick(ship, tick, POINT).x;
                    int oldest = Math.max(0, i - 20);
                    double average = i == 0 ? seen : (places[i] - places[oldest]) / (i - oldest);
                    assertTrue(Math.abs(seen - 3.0) <= Math.abs(average - 3.0) + 1e-9, "a slip of " + slip + (stays ? " that stays" : " for a tick")
                            + ", at tick " + tick + ": read " + seen + ", the plain average " + average);
                }
            }
        }
    }

    /**
     * A ship speeding up by 0.01 a tick every tick, seen from its first tick, never reads more than 3.5 ticks of its speeding up faster
     * from one tick to the next: the fit takes over from the plain average, which lags it 7 ticks by then, a quarter a tick, where all at
     * once it jumped 7.5.
     */
    @Test
    void aShipSpeedingUpSeenFromItsFirstTickReadsWithoutAJump() {
        Ship ship = new Ship();
        ShipMotion motion = new ShipMotion();
        double speed = 0.0;
        double x = 0.0;
        double before = 0.0;
        for (long tick = 100L; tick <= 140L; tick++) {
            if (tick > 100L) {
                speed += 0.01;
                x += speed;
                ship.moveTo(x);
            }
            double seen = motion.steadyPerTick(ship, tick, POINT).x;
            assertTrue(Math.abs(seen - before) <= 0.035 + 1e-9, "at tick " + tick + ": from " + before + " to " + seen);
            before = seen;
        }
        assertEquals(speed, before, 1e-9);
    }

    /**
     * Whatever a ship does (steady speeds, speeding up and slowing down, dead stops and sudden starts, a client's slips, stalls and
     * freezes, jitter, ticks no body read), what a body reads lies within the slowest and fastest of the window's own steps, each pose's place
     * less the one before over the ticks between: the fit never reads past what the ship did.
     */
    @Test
    void theReadingStaysWithinTheWindowsOwnSteps() {
        java.util.Random random = new java.util.Random(0);
        for (int run = 0; run < 400; run++) {
            Ship ship = new Ship();
            ShipMotion motion = new ShipMotion();
            double speed = random.nextDouble(-3.0, 3.0);
            double speedingUp = random.nextInt(3) == 0 ? 0.0 : random.nextDouble(-0.05, 0.05);
            double jitter = random.nextInt(3) == 0 ? random.nextDouble(0.0, 0.1) : 0.0;
            double x = 0.0;
            double slipped = 0.0;
            int frozen = 0;
            double shown = 0.0;
            java.util.List<Long> ticks = new java.util.ArrayList<>();
            java.util.List<Double> places = new java.util.ArrayList<>();
            for (long tick = 100L; tick <= 180L; tick++) {
                // Nothing else happens while a pose is frozen, so its catch-up stays under the 16 blocks a tick taken as a move, which
                // shifts the history (movedBy) in a way this test does not follow.
                switch (frozen > 0 ? -1 : random.nextInt(40)) {
                    case 0 -> speed = 0.0;
                    case 1 -> speed = random.nextDouble(-3.0, 3.0);
                    case 2 -> slipped += random.nextBoolean() ? speed : -speed;
                    case 3 -> speedingUp = -speedingUp;
                    case 4 -> frozen = Math.min(random.nextInt(2, 10), (int) (10.0 / Math.max(Math.abs(speed), 0.5)) - 1);
                    default -> { }
                }
                speed = Math.clamp(speed + speedingUp, -4.0, 4.0);
                x += speed;
                // A client's pose that freezes (a hitch) stays where it was, then catches up in one step.
                double place;
                if (frozen > 0) {
                    frozen--;
                    place = shown;
                } else {
                    place = x + slipped + (jitter > 0.0 ? random.nextGaussian() * jitter : 0.0);
                }
                shown = place;
                ship.moveTo(place);
                if (random.nextInt(8) == 0) {
                    continue;
                }
                double seen = motion.steadyPerTick(ship, tick, POINT).x;
                ticks.add(tick);
                places.add(place);
                double slowest = Double.POSITIVE_INFINITY;
                double fastest = Double.NEGATIVE_INFINITY;
                for (int i = places.size() - 1; i > 0 && ticks.get(i - 1) >= tick - 20L; i--) {
                    double step = (places.get(i) - places.get(i - 1)) / (ticks.get(i) - ticks.get(i - 1));
                    slowest = Math.min(slowest, step);
                    fastest = Math.max(fastest, step);
                }
                if (places.size() > 1 && ticks.get(places.size() - 2) >= tick - 20L) {
                    assertTrue(seen >= slowest - 1e-9 && seen <= fastest + 1e-9, "run " + run + ", tick " + tick + ": read " + seen
                            + ", the window's steps from " + slowest + " to " + fastest);
                }
            }
        }
    }

    /**
     * A client's pose that freezes and then catches up in one step (a hitch on the server of 200 ms or more) reads, until it catches up,
     * as a dead stop would, since nothing tells the two apart before then: the trade known issue L154 keeps. At 29 blocks a second
     * (1.45 a tick), three frozen poses read the plain average; from the fourth the fit takes part, and by the seventh it reads nothing
     * where the average still reads 0.94. After the catch-up, and through a freeze of any length, it never reads under nothing or over
     * the average, and once the catch-up is in it reads the plain average again.
     */
    @Test
    void aFrozenClientPoseReadsAsAStopUntilItCatchesUp() {
        for (int frozen : new int[] {3, 7}) {
            Ship ship = new Ship();
            ShipMotion motion = new ShipMotion();
            double[] places = new double[91];
            for (int i = 0; i <= 90; i++) {
                places[i] = 1.45 * (i > 50 && i <= 50 + frozen ? 50 : i);
                ship.moveTo(places[i]);
                double seen = motion.steadyPerTick(ship, 100L + i, POINT).x;
                int oldest = Math.max(0, i - 20);
                double average = i == 0 ? seen : (places[i] - places[oldest]) / (i - oldest);
                String at = frozen + " frozen poses, " + (i - 50) + " ticks after the last fresh one: read " + seen + ", the plain average " + average;
                if (frozen == 3 || i > 50 + frozen || i <= 53) {
                    assertEquals(average, seen, 1e-9, at);
                } else {
                    assertTrue(seen >= -1e-9 && seen <= average + 1e-9, at);
                }
                if (frozen == 7 && i == 57) {
                    assertEquals(0.0, seen, 1e-9, at);
                }
            }
        }
    }

    /**
     * A pose that is not a number, or is endless, reads without throwing (Math.clamp throws on such a bound, and the frame is read on
     * every player tick), and once it has left the window the ship reads its speed again.
     */
    @Test
    void aPoseThatIsNotANumberReadsWithoutThrowing() {
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
            Ship ship = new Ship();
            ShipMotion motion = new ShipMotion();
            double seen = 0.0;
            for (long tick = 100L; tick <= 150L; tick++) {
                ship.moveTo(tick == 125L ? bad : 0.2 * (tick - 100L));
                seen = motion.steadyPerTick(ship, tick, POINT).x;
            }
            assertEquals(0.2, seen, 1e-9, "after a pose of " + bad);
        }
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
