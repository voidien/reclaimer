package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ShipWatch;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipSpeedLimit;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ship layer's speed limit ({@code ship.motion.ShipSpeedLimit}, config {@code ships.speedLimit}). A ship is held to it, its spin kept;
 * the bench flies a thin deck flat-face-first into a one-block plate at several speeds, the worst case for passing through.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipSpeedLimitGameTests {
    private ShipSpeedLimitGameTests() {}

    public static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /**
     * Flies a deck straight up at {@code speed}, its one-block side first, toward a one-block plate {@code gap} blocks above its middle,
     * and after a second reports whether it passed through (the plate whole and the deck above it), broke through or stopped.
     */
    private static void flyIntoPlate(GameTestHelper helper, BlockPos pos, double speed, double gap, java.util.function.Consumer<Boolean> passed) {
        flyIntoPlate(helper, pos, speed, gap, new Quaterniond(), (level, top) -> {}, passed);
    }

    /** The same with the deck turned by {@code turn} and {@code extra} built on it first. */
    private static void flyIntoPlate(GameTestHelper helper, BlockPos pos, double speed, double gap, Quaterniond turn,
                                     java.util.function.BiConsumer<ServerLevel, BlockPos> extra, java.util.function.Consumer<Boolean> passed) {
        flyIntoPlate(helper, pos, speed, gap, turn, extra, deck -> {}, passed);
    }

    /** The same, with {@code atEnd} given the deck before it is removed, if it still is. */
    private static void flyIntoPlate(GameTestHelper helper, BlockPos pos, double speed, double gap, Quaterniond turn,
                                     java.util.function.BiConsumer<ServerLevel, BlockPos> extra, java.util.function.Consumer<HeldDecks.Deck> atEnd,
                                     java.util.function.Consumer<Boolean> passed) {
        flyIntoPlate(helper, pos, speed, gap, 0.0, turn, extra, (level, at) -> {}, atEnd, passed);
    }

    /** The same, the deck set {@code east} blocks east first and {@code world} built round it before it goes. */
    private static void flyIntoPlate(GameTestHelper helper, BlockPos pos, double speed, double gap, double east, Quaterniond turn,
                                     java.util.function.BiConsumer<ServerLevel, BlockPos> extra, java.util.function.BiConsumer<ServerLevel, BlockPos> world,
                                     java.util.function.Consumer<HeldDecks.Deck> atEnd, java.util.function.Consumer<Boolean> passed) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, 7, -6), pos.offset(6, 40, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, turn, extra);
            helper.runAfterDelay(20, () -> {
                // The deck is set going a fraction of a block lower or higher: where its physics steps fall against the plate.
                RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
                var pose = deck.ship().logicalPose();
                handle.teleport(new Vector3d(pose.position()).add(east, 12.0 - gap, 0), new Quaterniond(pose.orientation()));
                int plateY = pos.getY() + 12;
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                world.accept(space, pos);
                // A speed under zero means the limit, read now, once Sable's steps a tick have been counted.
                double going = speed < 0 ? ShipSpeedLimit.limit(space) : speed;
                ShipSpeed.set(deck.ship(), new Vec3(0, going, 0));
                // Watched every tick, so a deck that goes through and then breaks up on something still counts as through.
                double[] highest = {Double.NEGATIVE_INFINITY};
                watch(helper, deck, 20, highest, () -> {
                    double y = highest[0];
                    int plate = 0;
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                        plate += space.getBlockState(at).is(Blocks.STONE) ? 1 : 0;
                    }
                    boolean gone = deck.ship().isRemoved();
                    // Crashes break nothing in these batches, so a deck above the plate went through it.
                    boolean through = y > plateY + 1;
                    String outcome = through ? "PASSED THROUGH" : "stopped";
                    var sweeps = gone ? null : com.voidreclaimer.ship.motion.ShipSweeper.sweeps(deck.ship());
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT {}", String.format(Locale.ROOT, "%.1f b/s, gap %.2f, %d steps a tick: %s%s, deck top highest %.2f, plate %d of 81%s",
                            going, gap, com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), outcome, gone ? " (the deck broke up)" : "", y, plate,
                            sweeps == null ? "" : String.format(Locale.ROOT, "; %d fast steps, met ahead %d, stopped going deeper %d, last %d µs", sweeps.fastSteps,
                                    sweeps.swept, sweeps.stopped, sweeps.lastMicros)));
                    if (!gone) {
                        atEnd.accept(deck);
                        deck.remove(space);
                    }
                    passed.accept(through);
                });
            });
        });
    }

    /**
     * The highest a deck's top got after game tick {@code since}, from a watch of its history ({@link ShipWatch}); {@code above} is how far
     * the top is above its centre of mass, for a deck that doesn't turn.
     */
    static double highestTop(java.util.List<com.voidreclaimer.api.ship.ShipSample> samples, double above, long since) {
        double highest = Double.NEGATIVE_INFINITY;
        for (var sample : samples) {
            if (sample.tick() > since) {
                highest = Math.max(highest, sample.centreOfMass().y + above);
            }
        }
        return highest;
    }

    /**
     * The furthest a ship's centre of mass went in one tick, over a watch of its history ({@code ShipHistory}, sampled after every tick's
     * physics): a test's own tasks can skip ticks when several reschedule themselves, so they can't measure this.
     */
    static double furthestInATick(java.util.List<com.voidreclaimer.api.ship.ShipSample> samples) {
        double furthest = 0.0;
        for (int i = 1; i < samples.size(); i++) {
            var now = samples.get(i);
            var before = samples.get(i - 1);
            if (now.tick() - before.tick() == 1) {
                furthest = Math.max(furthest, now.centreOfMass().distanceTo(before.centreOfMass()));
            }
        }
        return furthest;
    }

    /** Keeps the highest the deck's top reaches over {@code ticks}, while it lasts, then runs {@code done}. */
    private static void watch(GameTestHelper helper, HeldDecks.Deck deck, int ticks, double[] highest, Runnable done) {
        watch(helper, deck, ticks, highest, () -> {}, done);
    }

    /** The same, running {@code each} at every watch too. */
    private static void watch(GameTestHelper helper, HeldDecks.Deck deck, int ticks, double[] highest, Runnable each, Runnable done) {
        if (!deck.ship().isRemoved()) {
            highest[0] = Math.max(highest[0], deck.world(deck.top()).y);
        }
        each.run();
        if (ticks == 0) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> watch(helper, deck, ticks - 1, highest, each, done));
    }

    private static final double[] BENCH_SPEEDS = {200, 150, 100, 75, 50};
    private static final double[] BENCH_GAPS = {11.0, 11.6, 12.2, 12.8};

    /**
     * Measures, at each speed and four places the steps can fall, whether a thin deck passes through a one-block plate: the worst case for
     * Sable, which checks for contacts at each physics step. Run by name: `tools/gametest.sh main shipSpeedLimitBench`.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "ship_speed_limit_bench")
    public static void shipSpeedLimitBench(GameTestHelper helper) {
        sweepSetup();
        ShipSpeedLimit.measuring = true;
        benchSpeed(helper, 0);
    }

    /** The configured limit and crash breaking before a sweep test changed them. */
    private static volatile Double limitBefore;
    private static volatile Boolean breaksBefore;

    /**
     * Each sweep test's setup: the owner's 200, whatever an older config file says, and crashes breaking nothing, so a deck can't break up
     * on its way through and a deck above the plate went through it.
     */
    public static void sweepSetup() {
        if (limitBefore == null) {
            limitBefore = Config.SHIP_SPEED_LIMIT.get();
            breaksBefore = Config.CRASH_BREAKS_BLOCKS.get();
        }
        Config.SHIP_SPEED_LIMIT.set(200.0);
        Config.CRASH_BREAKS_BLOCKS.set(false);
    }

    /** After each sweep batch, so a test that fails can't leave its settings for the rest of the run. */
    public static void sweepRestore() {
        if (limitBefore != null) {
            Config.SHIP_SPEED_LIMIT.set(limitBefore);
            Config.CRASH_BREAKS_BLOCKS.set(breaksBefore);
        }
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_wall")
    public static void afterWall(ServerLevel level) {
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_hollow")
    public static void afterHollow(ServerLevel level) {
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_turned")
    public static void afterTurned(ServerLevel level) {
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_head_on")
    public static void afterHeadOn(ServerLevel level) {
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_inside")
    public static void afterInside(ServerLevel level) {
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_ram")
    public static void afterRam(ServerLevel level) {
        sweepRestore();
    }

    /** After the batch, so a bench that fails can't leave every ship in the run without a limit. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_bench")
    public static void limitAgain(ServerLevel level) {
        ShipSpeedLimit.measuring = false;
        sweepRestore();
    }

    /** For the turned bench: the configured limit and the sweep before it changed them. */
    private static volatile Double benchLimitBefore;
    private static volatile Boolean benchSweepBefore;

    /**
     * The same with the deck tilted 30 degrees, so its edge meets the plate first: raw (no limit, no sweep), then swept (no limit). Run by
     * name: `tools/gametest.sh main shipSweepTurnedBench`.
     */
    @GameTest(template = "empty", timeoutTicks = 3600, batch = "ship_sweep_turned_bench")
    public static void shipSweepTurnedBench(GameTestHelper helper) {
        benchLimitBefore = Config.SHIP_SPEED_LIMIT.get();
        benchSweepBefore = Config.SHIP_SWEEP.get();
        sweepSetup();
        ShipSpeedLimit.measuring = true;
        turnedSpeed(helper, 0, "raw", () -> {
            ShipSpeedLimit.measuring = false;
            Config.SHIP_SPEED_LIMIT.set(10_000.0);
            Config.SHIP_SWEEP.set(true);
            turnedSpeed(helper, 0, "swept", helper::succeed);
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_turned_bench")
    public static void turnedBenchDone(ServerLevel level) {
        ShipSpeedLimit.measuring = false;
        sweepRestore();
        if (benchLimitBefore != null) {
            Config.SHIP_SPEED_LIMIT.set(benchLimitBefore);
            Config.SHIP_SWEEP.set(benchSweepBefore);
        }
    }

    private static final double[] TURNED_SPEEDS = {200, 150, 100, 75, 50, 40, 30, 20};

    private static void turnedSpeed(GameTestHelper helper, int index, String mode, Runnable then) {
        if (index == TURNED_SPEEDS.length) {
            then.run();
            return;
        }
        int[] done = {0};
        int[] through = {0};
        for (int i = 0; i < BENCH_GAPS.length; i++) {
            flyIntoPlate(helper, new BlockPos(6_400 + 100 * i, 200, 100 * index + (mode.equals("raw") ? 0 : 900)), TURNED_SPEEDS[index], BENCH_GAPS[i],
                    new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {}, passed -> {
                        through[0] += passed ? 1 : 0;
                        if (++done[0] == BENCH_GAPS.length) {
                            VoidReclaimer.LOGGER.info("SPEEDLIMIT {}", String.format(Locale.ROOT, "turned, %s, %.0f b/s at %d steps a tick: passed through %d of %d", mode,
                                    TURNED_SPEEDS[index], com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space(helper)), through[0], BENCH_GAPS.length));
                            turnedSpeed(helper, index + 1, mode, then);
                        }
                    });
        }
    }

    /**
     * What the sweep costs: eight thin decks flying up at the limit beside a stone wall for a second, two sweeps a tick each, measured over
     * the second half so the code has warmed. Logged as `SPEEDLIMIT cost` lines, with the ship cost readout. Run by name.
     */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_cost_bench")
    public static void afterCost(ServerLevel level) {
        sweepRestore();
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_cost_bench")
    public static void shipSweepCostBench(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        int decks = 8;
        java.util.List<HeldDecks.Deck> built = new java.util.ArrayList<>();
        for (int i = 0; i < decks; i++) {
            BlockPos pos = new BlockPos(7_000 + 100 * i, 200, 0);
            TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 220, 6))) {
                    if (!space.getBlockState(at).isAir()) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                built.add(HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {}));
                // A wall touching its east edge the whole way up, so every sweep has something to gather and merge.
                for (BlockPos wall : BlockPos.betweenClosed(pos.offset(3, -2, -3), pos.offset(3, 215, 3))) {
                    space.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
                }
                if (built.size() == decks) {
                    helper.runAfterDelay(20, () -> {
                        built.forEach(deck -> ShipSpeed.set(deck.ship(), new Vec3(0, ShipSpeedLimit.limit(space), 0)));
                        long[][] half = new long[decks][2];
                        helper.runAfterDelay(10, () -> {
                            for (int d = 0; d < decks; d++) {
                                var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(built.get(d).ship());
                                half[d][0] = sweeps == null ? 0 : sweeps.fastSteps;
                                half[d][1] = sweeps == null ? 0 : sweeps.totalMicros;
                            }
                            helper.runAfterDelay(10, () -> {
                                long steps = 0, micros = 0;
                                for (int d = 0; d < decks; d++) {
                                    var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(built.get(d).ship());
                                    if (sweeps != null) {
                                        steps += sweeps.fastSteps - half[d][0];
                                        micros += sweeps.totalMicros - half[d][1];
                                    }
                                }
                                VoidReclaimer.LOGGER.info("SPEEDLIMIT cost: {}", String.format(Locale.ROOT, "%d decks at %.0f b/s, %d steps a tick: %d sweeps, %.1f µs each, %.3f ms a tick for all",
                                        decks, ShipSpeedLimit.limit(space), com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), steps, steps == 0 ? 0.0 : micros / (double) steps,
                                        micros / 1000.0 / 10.0));
                                com.voidreclaimer.debug.ShipCost.lines(helper.getLevel().getServer()).stream().limit(1)
                                        .forEach(line -> VoidReclaimer.LOGGER.info("SPEEDLIMIT cost: {}", line));
                                built.forEach(deck -> {
                                    if (!deck.ship().isRemoved()) {
                                        deck.remove(space);
                                    }
                                });
                                helper.succeed();
                            });
                        });
                    });
                }
            });
        }
    }

    private static void benchSpeed(GameTestHelper helper, int index) {
        if (index == BENCH_SPEEDS.length) {
            helper.succeed();
            return;
        }
        int[] done = {0};
        int[] through = {0};
        for (int i = 0; i < BENCH_GAPS.length; i++) {
            flyIntoPlate(helper, new BlockPos(4_400 + 100 * i, 200, 100 * index), BENCH_SPEEDS[index], BENCH_GAPS[i], passed -> {
                through[0] += passed ? 1 : 0;
                if (++done[0] == BENCH_GAPS.length) {
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT {}", String.format(Locale.ROOT, "%.0f b/s at %d steps a tick: passed through %d of %d", BENCH_SPEEDS[index],
                            com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space(helper)), through[0], BENCH_GAPS.length));
                    benchSpeed(helper, index + 1);
                }
            });
        }
    }

    /**
     * The limit's promise: a thin deck flown flat into a one-block plate at the speed limit, wherever its physics steps fall, never passes
     * through. At Sable's two steps a tick it goes five blocks a step at 200, so the sweep of fast ships is what stops it; with the sweep
     * off, the limit follows Sable's steps instead.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_speed_limit_wall")
    public static void aShipAtTheSpeedLimitNeverPassesThroughAThinWall(GameTestHelper helper) {
        sweepSetup();
        int[] done = {0};
        int[] through = {0};
        for (int i = 0; i < BENCH_GAPS.length; i++) {
            flyIntoPlate(helper, new BlockPos(5_000 + 100 * i, 200, 0), -1, BENCH_GAPS[i], passed -> {
                through[0] += passed ? 1 : 0;
                if (++done[0] == BENCH_GAPS.length) {
                    String facts = String.format(Locale.ROOT, "passed through %d of %d at the limit, %.1f (config %.1f, %d steps a tick)", through[0],
                            BENCH_GAPS.length, ShipSpeedLimit.limit(space(helper)), Config.SHIP_SPEED_LIMIT.get(),
                            com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space(helper)));
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT wall: {}", facts);
                    helper.assertTrue(through[0] == 0, "a ship at the speed limit passed through a thin wall: " + facts);
                    helper.succeed();
                }
            });
        }
    }

    /** Runs {@code fly} at each of the bench's four step positions and fails if any passed through. */
    private static void atEveryGap(GameTestHelper helper, String what, java.util.function.BiConsumer<Double, java.util.function.Consumer<Boolean>> fly) {
        int[] done = {0};
        int[] through = {0};
        for (double gap : BENCH_GAPS) {
            fly.accept(gap, passed -> {
                through[0] += passed ? 1 : 0;
                if (++done[0] == BENCH_GAPS.length) {
                    String facts = String.format(Locale.ROOT, "%s: passed through %d of %d at %.1f, %d steps a tick", what, through[0], BENCH_GAPS.length,
                            ShipSpeedLimit.limit(space(helper)), com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space(helper)));
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT {}", facts);
                    helper.assertTrue(through[0] == 0, facts);
                    helper.succeed();
                }
            });
        }
    }

    /** A hollow hull, five blocks a side with one-block walls, flown roof first into the plate at the limit: neither wall gets through. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_hollow")
    public static void aHollowShipAtTheLimitStopsAtAThinWall(GameTestHelper helper) {
        sweepSetup();
        int[] i = {0};
        atEveryGap(helper, "a hollow hull", (gap, passed) -> flyIntoPlate(helper, new BlockPos(5_000 + 100 * i[0]++, 200, 200), -1, gap + 4, new Quaterniond(),
                (level, top) -> {
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(-2, 0, -2), top.offset(2, 3, 2))) {
                        boolean wall = Math.abs(at.getX() - top.getX()) == 2 || Math.abs(at.getZ() - top.getZ()) == 2 || at.getY() == top.getY() + 3;
                        if (wall) {
                            level.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                        }
                    }
                }, passed));
    }

    /** A thin deck tilted 30 degrees, flown into the plate at the limit: its corner meets it first, and it stops. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_turned")
    public static void aTurnedShipAtTheLimitStopsAtAThinWall(GameTestHelper helper) {
        sweepSetup();
        int[] i = {0};
        atEveryGap(helper, "a turned deck", (gap, passed) -> flyIntoPlate(helper, new BlockPos(5_000 + 100 * i[0]++, 200, 400), -1, gap,
                new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {}, passed));
    }

    /**
     * A deck already 0.3 into the plate and still going in at the limit, as a hit on an edge can leave a ship: the sweep stops what drives
     * it deeper where it is, and it doesn't come out the far side. Sable alone would stop a flat deck here too, so the test also asks that
     * the sweep did.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_inside")
    public static void aShipDrivenIntoAWallIsStoppedThere(GameTestHelper helper) {
        sweepSetup();
        // A gap of 0.7 from the deck's middle to the plate puts its top 0.3 into it.
        long[] stopped = {-1};
        flyIntoPlate(helper, new BlockPos(5_000, 200, 800), -1, 0.7, new Quaterniond(), (level, top) -> {}, deck -> {
            var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(deck.ship());
            stopped[0] = sweeps == null ? 0 : sweeps.stopped;
        }, passed -> {
            VoidReclaimer.LOGGER.info("SPEEDLIMIT inside: passed through {}, stopped going deeper {} times", passed, stopped[0]);
            helper.assertTrue(!passed && stopped[0] >= 1, "a ship driven into a wall at the limit: passed through " + passed + ", stopped by the sweep "
                    + stopped[0] + " times");
            helper.succeed();
        });
    }

    /** Two thin decks flown at each other, each at the limit, closing ten blocks a step: they meet, and neither passes through the other. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_head_on")
    public static void twoShipsHeadOnAtTheLimitMeet(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos low = new BlockPos(5_000, 200, 600);
        BlockPos high = low.above(16);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(low.offset(-6, -6, -6), high.offset(6, 6, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck rising = HeldDecks.build(space, low, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck falling = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(rising.ship(), new Vec3(0, limit, 0));
                ShipSpeed.set(falling.ship(), new Vec3(0, -limit, 0));
                helper.runAfterDelay(20, () -> {
                    double up = rising.ship().isRemoved() ? Double.NaN : rising.world(rising.top()).y;
                    double down = falling.ship().isRemoved() ? Double.NaN : falling.world(falling.top()).y;
                    String facts = String.format(Locale.ROOT, "at %.1f each, %d steps a tick: the rising deck's top at %.2f, the falling one's at %.2f", limit,
                            com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), up, down);
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT head-on: {}", facts);
                    helper.assertTrue(!Double.isNaN(up) && !Double.isNaN(down) && down > up, "two ships head on passed through each other: " + facts);
                    if (!rising.ship().isRemoved()) {
                        rising.remove(space);
                    }
                    if (!falling.ship().isRemoved()) {
                        falling.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A deck at the limit rams an equal one sitting still: they share the crash by their masses, no bounce, so the one hit goes on at
     * half the speed, and the two keep together. Crashes break no blocks in its batch, or at this speed the decks would break up.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_ram")
    public static void aFastShipRammingAStillOneSharesItsSpeed(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos low = new BlockPos(5_000, 200, 1_000);
        BlockPos high = low.above(12);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(low.offset(-6, -6, -6), high.offset(6, 6, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck ram = HeldDecks.build(space, low, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck hit = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(!ram.ship().isRemoved() && !hit.ship().isRemoved(), "a deck broke up with crashes breaking nothing");
                    double hitSpeed = RigidBodyHandle.of(hit.ship()).getLinearVelocity(new Vector3d()).y;
                    double ramSpeed = RigidBodyHandle.of(ram.ship()).getLinearVelocity(new Vector3d()).y;
                    String facts = String.format(Locale.ROOT, "rammed at %.1f: the one hit goes %.2f, the rammer %.2f", limit, hitSpeed, ramSpeed);
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT ram: {}", facts);
                    helper.assertTrue(Math.abs(hitSpeed - limit / 2) < limit * 0.15 && Math.abs(ramSpeed - limit / 2) < limit * 0.15,
                            "a ship rammed by an equal one at the limit: " + facts);
                    // The trace (debug sweep) keeps both sides of the crash: the rammer stopped against the other, the other pushed.
                    var rammer = com.voidreclaimer.ship.motion.ShipSweeper.trace(ram.ship());
                    var rammed = com.voidreclaimer.ship.motion.ShipSweeper.trace(hit.ship());
                    String rammerLines = rammer == null ? "no trace" : String.join(" | ", rammer.lines("rammer", 2));
                    String rammedLines = rammed == null ? "no trace" : String.join(" | ", rammed.lines("rammed", 2));
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT ram trace: {} || {}", rammerLines, rammedLines);
                    String other = com.voidreclaimer.ship.motion.ShipSweeper.name(hit.ship());
                    helper.assertTrue(rammer != null && rammer.steps().stream().anyMatch(step -> step.events.stream().anyMatch(event ->
                            event instanceof com.voidreclaimer.debug.SweepTrace.Stopped stop && stop.with().equals(other))),
                            "the rammer's trace has no stop against " + other + ": " + rammerLines);
                    String by = com.voidreclaimer.ship.motion.ShipSweeper.name(ram.ship());
                    helper.assertTrue(rammed != null && rammed.steps().stream().anyMatch(step -> step.events.stream().anyMatch(event ->
                            event instanceof com.voidreclaimer.debug.SweepTrace.Pushed push && push.by().equals(by) && push.given() > limit * 0.3)),
                            "the rammed deck's trace has no push from " + by + ": " + rammedLines);
                    // And the ship overlay draws the meetings: where the rammer met the other and where it stopped against it.
                    var shapes = new com.voidreclaimer.debug.DebugShapes();
                    var shown = new java.util.ArrayList<String>();
                    com.voidreclaimer.debug.ShipOverlay.add(space, ram.world(ram.top()), 32, shapes, shown);
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT ram overlay: {}", String.join(" | ", shown));
                    long met = shapes.lines().stream().filter(line -> line.colour() == com.voidreclaimer.debug.ShipOverlay.SWEEP_MET).count();
                    helper.assertTrue(shown.stream().anyMatch(line -> line.contains("sweep: met " + other)) && shown.stream().anyMatch(line -> line.contains("sweep: stopped against " + other))
                            && met >= 2 * 13, "the overlay draws " + met + " sweep lines, with facts " + shown);
                    ram.remove(space);
                    hit.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A deck flying up 0.01 into a stone wall beside it, as a glancing hit leaves a ship, toward a one-block plate across the wall: being in
     * the wall is no reason not to sweep, so it stops at the plate.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_slide")
    public static void aShipSlidingAlongAWallStopsAtAFin(GameTestHelper helper) {
        sweepSetup();
        int[] i = {0};
        atEveryGap(helper, "a deck sliding along a wall", (gap, passed) -> flyIntoPlate(helper, new BlockPos(5_000 + 100 * i[0]++, 200, 1_200), -1, gap, 0.01,
                new Quaterniond(), (level, top) -> {}, (level, at) -> {
                    // Its east edge is at x + 3, and 0.01 past it once set east.
                    for (BlockPos wall : BlockPos.betweenClosed(at.offset(3, -2, -3), at.offset(3, 11, 3))) {
                        level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
                    }
                }, deck -> {}, passed));
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_slide")
    public static void afterSlide(ServerLevel level) {
        sweepRestore();
    }

    /**
     * A deck at the limit rams an equal one, and pushes it into a one-block plate above, at four distances so the steps fall differently:
     * neither goes through, the one pushed nor the one pushing, and the one pushed gets no more than 0.1 into the plate.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_push")
    public static void aShipPushingAnotherIntoAWallStopsWithIt(GameTestHelper helper) {
        sweepSetup();
        pushIntoPlate(helper, 1_400, 2, null, 2, null, "a ship pushed into a wall, or the one pushing it, went through");
    }

    /**
     * A deck 13 blocks square rams one 5 square, nearly seven times lighter, and pushes it into a plate, at four distances. Shared by mass,
     * the heavy one lost an eighth of its speed at each pass and still drove the light one into the plate when the passes ran out; the light
     * one held against the plate counts as the plate, so the heavy one stops at it in two passes.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_push")
    public static void aHeavyShipPushingALightOneIntoAWallStopsWithIt(GameTestHelper helper) {
        sweepSetup();
        pushIntoPlate(helper, 2_000, 6, null, 2, null, "a light ship pushed into a wall by a heavy one, or the heavy one, went through");
    }

    /**
     * A deck {@code 2 * ramHalf + 1} blocks square (named {@code ramName}, if not null) at the limit rams a deck {@code 2 * pushedHalf + 1}
     * square (named {@code pushedName}), at four distances, and pushes it into a one-block plate above: neither goes through, the one pushed gets no more
     * than 0.1 into the plate, neither goes further in any tick than the limit takes it (nothing gained speed between them), and the sweep's
     * passes never ran out with something still changing.
     */
    public static void pushIntoPlate(GameTestHelper helper, int z, int ramHalf, @javax.annotation.Nullable String ramName, int pushedHalf,
                              @javax.annotation.Nullable String pushedName, String what) {
        pushIntoPlate(helper, z, ramHalf, ramName, pushedHalf, pushedName, false, what);
    }

    /** The same; with {@code mustRunOut}, the sweep's passes must have run out (forced by a cap), where otherwise they never may. */
    public static void pushIntoPlate(GameTestHelper helper, int z, int ramHalf, @javax.annotation.Nullable String ramName, int pushedHalf,
                              @javax.annotation.Nullable String pushedName, boolean mustRunOut, String what) {
        ServerLevel space = space(helper);
        double[] above = {10.0, 10.6, 11.2, 11.8};
        int[] done = {0};
        java.util.List<String> failures = new java.util.ArrayList<>();
        for (int i = 0; i < above.length; i++) {
            BlockPos low = new BlockPos(5_000 + 100 * i, 200, z);
            BlockPos high = low.above(12);
            double plateAbove = above[i];
            TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
                for (BlockPos at : BlockPos.betweenClosed(low.offset(-ramHalf - 4, -6, -ramHalf - 4), high.offset(ramHalf + 4, 20, ramHalf + 4))) {
                    if (!space.getBlockState(at).isAir()) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                HeldDecks.Deck ram = HeldDecks.build(space, low, ramHalf, new Quaterniond(), (level, top) -> {});
                HeldDecks.Deck pushed = HeldDecks.build(space, high, pushedHalf, new Quaterniond(), (level, top) -> {});
                if (ramName != null) {
                    ram.ship().setName(ramName);
                }
                if (pushedName != null) {
                    pushed.ship().setName(pushedName);
                }
                helper.runAfterDelay(20, () -> {
                    // The pushed deck is set so its top is plateAbove below the plate, which is on whole blocks.
                    int plateY = high.getY() + 12;
                    var pose = pushed.ship().logicalPose();
                    RigidBodyHandle.of(pushed.ship()).teleport(new Vector3d(pose.position()).add(0, 11.0 - plateAbove, 0), new Quaterniond(pose.orientation()));
                    for (BlockPos at : BlockPos.betweenClosed(high.offset(-4, 12, -4), high.offset(4, 12, 4))) {
                        space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                    }
                    double limit = ShipSpeedLimit.limit(space);
                    ShipSpeed.set(ram.ship(), new Vec3(0, limit, 0));
                    long since = space.getGameTime();
                    double[] highestPushed = {Double.NEGATIVE_INFINITY};
                    double[] highestRam = {Double.NEGATIVE_INFINITY};
                    double[] furthestSeen = {0.0};
                    // The test's own sampling can skip ticks: the highest the pushed deck's top got, and the furthest either went in one tick
                    // (faster than the limit for a step shows as more than the limit's tick), from the ship history's exact samples. Through a
                    // watch, which copies them as they come: the history keeps ShipHistory.KEPT ticks, and 20 watches have taken over 40 ticks
                    // when the server lagged, so a peak early in the push had dropped out by the end (a deck that reached the plate read as
                    // 10 short). From the sample of this tick on, taken before the teleport above, as the pairs of ticks were always read.
                    double pushedAbove = pushed.world(pushed.top()).y - com.voidreclaimer.ship.motion.ShipHistory.centreOfMass(pushed.ship()).y;
                    ShipWatch pushedWatch = ShipWatch.of(pushed.ship(), since - 1);
                    ShipWatch ramWatch = ShipWatch.of(ram.ship(), since - 1);
                    Runnable fromHistory = () -> {
                        highestPushed[0] = Math.max(highestPushed[0], highestTop(pushedWatch.samples(), pushedAbove, since));
                        furthestSeen[0] = Math.max(furthestInATick(ramWatch.samples()), furthestInATick(pushedWatch.samples()));
                    };
                    watch(helper, pushed, 20, highestPushed, () -> {});
                    watch(helper, ram, 20, highestRam, () -> {
                        pushedWatch.close();
                        ramWatch.close();
                        fromHistory.run();
                        double pushedTop = pushed.world(pushed.top()).y;
                        double ramTop = ram.world(ram.top()).y;
                        var ramSweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(ram.ship());
                        var pushedSweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(pushed.ship());
                        long ranOut = (ramSweeps == null ? 0 : ramSweeps.ranOut) + (pushedSweeps == null ? 0 : pushedSweeps.ranOut);
                        double furthest = furthestSeen[0];
                        String facts = String.format(Locale.ROOT, "plate %.1f above: the pushed deck's top reached %.2f and ended at %.2f, the ram's ended at %.2f, the plate at %d,"
                                + " passes ran out %d times, furthest in a tick %.2f (the limit's %.2f)", plateAbove, highestPushed[0], pushedTop, ramTop, plateY, ranOut,
                                furthest, limit / 20.0);
                        VoidReclaimer.LOGGER.info("SPEEDLIMIT push ({}): {}", ramName == null ? 2 * ramHalf + 1 + " square" : ramName, facts);
                        // Pushed up to the plate, unless the passes were capped: then a stack can stay held a while, and only safety counts. Within
                        // a physics step's travel: the history is sampled once a tick, after both steps, so a deck that bounces off the plate
                        // mid-tick is seen up to a step short of it.
                        boolean reached = mustRunOut || highestPushed[0] > plateY - limit / 40.0 - 1.0;
                        if (!(highestPushed[0] < plateY + 0.1 && reached && ramTop < pushedTop && (mustRunOut ? ranOut > 0 : ranOut == 0)
                                && furthest < limit / 20.0 * 1.1)) {
                            var ramTrace = com.voidreclaimer.ship.motion.ShipSweeper.trace(ram.ship());
                            var pushedTrace = com.voidreclaimer.ship.motion.ShipSweeper.trace(pushed.ship());
                            failures.add(facts);
                            VoidReclaimer.LOGGER.info("SPEEDLIMIT push failed, plate {} above: ram {} || pushed {}", plateAbove,
                                    ramTrace == null ? "none" : String.join(" | ", ramTrace.lines("ram", 2)),
                                    pushedTrace == null ? "none" : String.join(" | ", pushedTrace.lines("pushed", 2)));
                        }
                        ram.remove(space);
                        pushed.remove(space);
                        if (++done[0] == above.length) {
                            helper.assertTrue(failures.isEmpty(), what + ": " + failures);
                            helper.succeed();
                        }
                    });
                });
            });
        }
    }

    /**
     * A deck driven east into a wall it touches, and in the same step a deck at the limit from below into it, side-on along the wall: the
     * first is held against the wall only eastward, so the one from below shoves it up, the two sharing the stop by mass, where a held ship
     * counted as the wall from every side once stopped the one from below dead.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_sweep_push")
    public static void aShipHeldAgainstAWallIsShovedAlongIt(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos held = new BlockPos(5_000, 200, 3_800);
        BlockPos below = held.offset(-1, -12, 0);
        TestAreas.inEntityTickingArea(helper, space, held, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(held.offset(-8, -16, -8), held.offset(8, 12, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            // Built first, so it is swept first and is already held when the other meets it.
            HeldDecks.Deck wallward = HeldDecks.build(space, held, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck rising = HeldDecks.build(space, below, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                // The wall: the column of blocks just east of the first deck, whose east face is at x + 3; the deck 0.005 into it, and the
                // rising deck's top 0.005 into the first's bottom, one block west so it doesn't touch the wall.
                for (BlockPos at : BlockPos.betweenClosed(held.offset(3, -6, -4), held.offset(3, 6, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                var pose = wallward.ship().logicalPose();
                RigidBodyHandle.of(wallward.ship()).teleport(new Vector3d(pose.position()).add(0.005, 0, 0), new Quaterniond(pose.orientation()));
                var risingPose = rising.ship().logicalPose();
                RigidBodyHandle.of(rising.ship()).teleport(new Vector3d(risingPose.position()).add(0, 11.005, 0), new Quaterniond(risingPose.orientation()));
                double limit = ShipSpeedLimit.limit(space);
                ShipSpeed.set(wallward.ship(), new Vec3(100, 0, 0));
                ShipSpeed.set(rising.ship(), new Vec3(0, limit, 0));
                helper.runAfterDelay(1, () -> {
                    Vector3d shoved = RigidBodyHandle.of(wallward.ship()).getLinearVelocity(new Vector3d());
                    Vector3d rose = RigidBodyHandle.of(rising.ship()).getLinearVelocity(new Vector3d());
                    var trace = com.voidreclaimer.ship.motion.ShipSweeper.trace(wallward.ship());
                    var risingTrace = com.voidreclaimer.ship.motion.ShipSweeper.trace(rising.ship());
                    String facts = String.format(Locale.ROOT, "the deck against the wall goes %s, the one from below %s; traces %s || %s", shoved, rose,
                            trace == null ? "none" : String.join(" | ", trace.lines("against the wall", 2)),
                            risingTrace == null ? "none" : String.join(" | ", risingTrace.lines("from below", 2)));
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT side-on: {}", facts);
                    helper.assertTrue(shoved.x < 5.0 && shoved.y > 0.3 * limit && rose.y < 0.7 * limit,
                            "a ship held against a wall, hit side-on, is shoved along it by mass: " + facts);
                    wallward.remove(space);
                    rising.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * The sweep held to two passes a step ({@code debug sweep passes 2}), so a push into a wall runs out of passes: the ships the last pass
     * still changed are held in place for that step and given their speed back, so the push still reaches the plate and settles a step or
     * two later, neither deck going through it nor faster than the limit. (At one pass a ship slowed for what it meets is held every step
     * and never reaches it.)
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_passes")
    public static void aPushThatRunsOutOfPassesIsHeldInPlace(GameTestHelper helper) {
        sweepSetup();
        com.voidreclaimer.ship.motion.ShipSweeper.setPasses(2);
        pushIntoPlate(helper, 4_400, 2, null, 2, null, true, "a push that ran out of passes went through the wall or gained speed");
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_passes")
    public static void afterPasses(ServerLevel level) {
        com.voidreclaimer.ship.motion.ShipSweeper.setPasses(0);
        sweepRestore();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_push")
    public static void afterPush(ServerLevel level) {
        sweepRestore();
    }

    /**
     * Two decks flush one on the other, flying up together at 100 into a one-block plate: the front one stops at the plate and the rear one
     * at the front one, each no more than 0.1 into what it meets, so the one behind isn't carried into the one ahead when that one is slowed.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_pair")
    public static void aTouchingPairStopsTogetherAtAWall(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos low = new BlockPos(5_000, 200, 1_600);
        BlockPos high = low.above(12);
        TestAreas.inEntityTickingArea(helper, space, low, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(low.offset(-6, -6, -6), high.offset(6, 20, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck rear = HeldDecks.build(space, low, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck front = HeldDecks.build(space, high, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                // The front deck brought down onto the rear one, flush: its bottom where the rear one's top is.
                var pose = front.ship().logicalPose();
                RigidBodyHandle.of(front.ship()).teleport(new Vector3d(pose.position()).add(0, -11, 0), new Quaterniond(pose.orientation()));
                int plateY = low.getY() + 12;
                for (BlockPos at : BlockPos.betweenClosed(low.offset(-4, 12, -4), low.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                helper.runAfterDelay(1, () -> {
                    ShipSpeed.set(rear.ship(), new Vec3(0, 100, 0));
                    ShipSpeed.set(front.ship(), new Vec3(0, 100, 0));
                    double[] frontTop = {Double.NEGATIVE_INFINITY};
                    double[] gap = {Double.POSITIVE_INFINITY};
                    pairWatch(helper, rear, front, 20, frontTop, gap, () -> {
                        String facts = String.format(Locale.ROOT, "the front deck's top got %.3f into the plate, the rear deck's top %.3f into the front one", frontTop[0] - plateY, -gap[0]);
                        VoidReclaimer.LOGGER.info("SPEEDLIMIT pair: {}", facts);
                        helper.assertTrue(frontTop[0] - plateY < 0.1 && -gap[0] < 0.1, "a touching pair at a wall: " + facts);
                        rear.remove(space);
                        front.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** The front deck's highest top and the least room between the rear deck's top and the front deck's bottom, over {@code ticks}. */
    private static void pairWatch(GameTestHelper helper, HeldDecks.Deck rear, HeldDecks.Deck front, int ticks, double[] frontTop, double[] gap, Runnable done) {
        if (!rear.ship().isRemoved() && !front.ship().isRemoved()) {
            double frontY = front.world(front.top()).y;
            frontTop[0] = Math.max(frontTop[0], frontY);
            gap[0] = Math.min(gap[0], (frontY - 1.0) - rear.world(rear.top()).y);
        }
        if (ticks == 0) {
            done.run();
            return;
        }
        helper.runAfterDelay(1, () -> pairWatch(helper, rear, front, ticks - 1, frontTop, gap, done));
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_pair")
    public static void afterPair(ServerLevel level) {
        sweepRestore();
    }

    /**
     * A deck tumbling at 3 radians a second about a level axis flies up at 60 into a wide plate reaching off to its side, one box forty-odd
     * blocks across whose middle is twenty from the deck: measured there, the turn would cancel the closing (3 x 20 = 60) and the deck would
     * never be stopped. Where they touch is under the deck, so it is stopped at the plate, going nowhere into it afterwards.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_tumble")
    public static void aTumblingShipMeetsAWideWallWhereItTouches(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos pos = new BlockPos(5_000, 200, 1_800);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(46, 20, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                int plateY = pos.getY() + 8;
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 8, -4), pos.offset(44, 8, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                ShipSpeed.set(deck.ship(), new Vec3(0, 60, 0));
                ShipSpeed.spin(deck.ship(), new Vec3(0, 0, Math.toDegrees(-3.0)));
                double[] highest = {Double.NEGATIVE_INFINITY};
                watch(helper, deck, 20, highest, () -> {
                    double back = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d()).y;
                    String facts = String.format(Locale.ROOT, "top highest %.2f against a plate at %d, now going %.2f up", highest[0], plateY, back);
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT tumble: {}", facts);
                    helper.assertTrue(highest[0] < plateY + 1 && Math.abs(back) < 5.0, "a tumbling ship at a wide wall, not stopped or kicked off: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_tumble")
    public static void afterTumble(ServerLevel level) {
        sweepRestore();
    }

    /** A ship sent faster than the limit is cut back to it within a physics step, along the same line, its spin as it was. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_speed_limit")
    public static void aShipIsHeldToTheSpeedLimit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4_900, 200, 0);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                double limit = ShipSpeedLimit.limit(space);
                RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
                ShipSpeed.set(deck.ship(), new Vec3(0, limit * 1.5, 0));
                ShipSpeed.spin(deck.ship(), new Vec3(0, 20, 0));
                helper.runAfterDelay(2, () -> {
                    Vector3d velocity = handle.getLinearVelocity(new Vector3d());
                    Vector3d spin = handle.getAngularVelocity(new Vector3d());
                    String facts = String.format(Locale.ROOT, "going %s at %.4f against a limit of %.1f (%d steps a tick), spinning %.4f rad/s, held %d steps",
                            velocity, velocity.length(), limit, com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), spin.y, ShipSpeedLimit.limited(deck.ship()));
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT held: {}", facts);
                    helper.assertTrue(velocity.length() <= limit + 1.0E-6 && velocity.length() > limit - 1.0E-3 && Math.abs(velocity.x) < 1.0E-6
                            && Math.abs(velocity.z) < 1.0E-6 && Math.abs(spin.y - Math.toRadians(20)) < 1.0E-6 && ShipSpeedLimit.limited(deck.ship()) > 0,
                            "a ship over the limit: " + facts);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * An addon gives two ships their own limits ({@code ShipSpeedLimitEvent}, test listeners on ships named {@code vr_test_limit_50} and
     * {@code vr_test_limit_300}): sent at 150 the first is cut back to 50, and sent at 280 the second keeps it, over the config's 200. Each
     * is asked once a second, not every step.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_speed_limit_own")
    public static void anAddonCanGiveAShipItsOwnLimit(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos slowAt = new BlockPos(4_600, 200, 0);
        BlockPos fastAt = new BlockPos(4_600, 200, 20);
        TestAreas.inEntityTickingArea(helper, space, slowAt, 2, () -> {
            HeldDecks.Deck slow = HeldDecks.build(space, slowAt, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck fast = HeldDecks.build(space, fastAt, 2, new Quaterniond(), (level, top) -> {});
            slow.ship().setName(TestEventListeners.LIMIT_50);
            fast.ship().setName(TestEventListeners.LIMIT_300);
            helper.runAfterDelay(20, () -> {
                ShipSpeed.set(slow.ship(), new Vec3(0, 150, 0));
                ShipSpeed.set(fast.ship(), new Vec3(0, 280, 0));
                helper.runAfterDelay(2, () -> {
                    double slowSpeed = RigidBodyHandle.of(slow.ship()).getLinearVelocity(new Vector3d()).length();
                    double fastSpeed = RigidBodyHandle.of(fast.ship()).getLinearVelocity(new Vector3d()).length();
                    String speeds = String.format(Locale.ROOT, "the one held to 50 goes %.3f, the one let go 300 goes %.3f, the config's limit %.1f", slowSpeed, fastSpeed,
                            Config.SHIP_SPEED_LIMIT.get());
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT own: {}", speeds);
                    helper.assertTrue(Math.abs(slowSpeed - 50.0) < 1.0E-3 && Math.abs(fastSpeed - 280.0) < 1.0, "ships with their own limits: " + speeds);
                    // Stopped, then asked again over two seconds: once when first needed, and about once a second.
                    ShipSpeed.set(slow.ship(), Vec3.ZERO);
                    ShipSpeed.set(fast.ship(), Vec3.ZERO);
                    int before = asks(slow) + asks(fast);
                    helper.runAfterDelay(40, () -> {
                        int asked = asks(slow) + asks(fast) - before;
                        String facts = speeds + String.format(Locale.ROOT, "; asked %d times in 40 ticks for the two (%d before)", asked, before);
                        VoidReclaimer.LOGGER.info("SPEEDLIMIT own asks: {}", facts);
                        helper.assertTrue(asked >= 2 && asked <= 6, "each ship's limit is asked about once a second: " + facts);
                        slow.remove(space);
                        fast.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * An addon's handler of {@code ShipSpeedLimitEvent} throws for a ship (test listener on {@code vr_test_limit_throws}): the ship keeps
     * the config's limit, and the step it was asked in goes on, so sent at 250 it is still cut back to the config's 200.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "ship_speed_limit_throws")
    public static void anAddonThatThrowsLeavesTheConfigLimit(GameTestHelper helper) {
        sweepSetup();
        ServerLevel space = space(helper);
        BlockPos at = new BlockPos(4_600, 200, 40);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {});
            deck.ship().setName(TestEventListeners.LIMIT_THROWS);
            helper.runAfterDelay(ShipSpeedLimit.ASK_TICKS + 5, () -> {
                double limit = ShipSpeedLimit.limit(space, deck.ship());
                double config = Config.SHIP_SPEED_LIMIT.get();
                helper.assertTrue(limit == config, "a throwing addon's ship has the limit " + limit + ", not the config's " + config);
                ShipSpeed.set(deck.ship(), new Vec3(0, config + 50.0, 0));
                helper.runAfterDelay(2, () -> {
                    double speed = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d()).length();
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT throws: limit {}, sent at {}, goes {}", limit, config + 50.0, speed);
                    helper.assertTrue(Math.abs(speed - config) < 1.0E-3, "sent at " + (config + 50.0) + ", a throwing addon's ship goes " + speed);
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }

    private static int asks(HeldDecks.Deck deck) {
        var count = TestEventListeners.LIMIT_ASKS.get(deck.ship().getUniqueId());
        return count == null ? 0 : count.get();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_own")
    public static void afterOwn(ServerLevel level) {
        sweepRestore();
    }

    /** How far each spinning beam's wall stands off its -z side, in blocks: four, so one of them is crossed between two steps without the sweep. */
    private static final int[] SPIN_WALLS = {2, 3, 4, 5};

    /** The most of its spin a beam stopped by the turn stop may keep, or turn back the other way with: Sable's contact may push it a little. */
    private static final double SPIN_BACK = 0.1;

    /**
     * i113: a beam 41 blocks long spinning in place at 600 degrees a second, a tip going five blocks a step, beside a bedrock wall one block
     * thick across the circle its +x side sweeps from 9 blocks out, 2 to 5 blocks off. Its middle never moves, so before the sweep counted
     * spin it was never swept, and a tip could go straight through between two steps. No part of it may end up past the wall's far face,
     * where the wall stands, in its first 10 ticks.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_spin")
    public static void aLongDeckSpinningInPlaceNeverPassesAWallBesideItsTip(GameTestHelper helper) {
        sweepSetup();
        spinBesideWalls(helper, new BlockPos(7_000, 200, 16_000), 20, 600.0);
    }

    /**
     * i113's review, finding 3: a beam 61 blocks long at 900 degrees a second, a tip going 24 blocks a tick, meets its wall with the edge
     * of a tip turned well past square. Each piece of it is done with the wall on its own, so the pieces nearer the middle are still swept.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_sweep_spin")
    public static void aLongerDeckSpinningFasterNeverPassesAWallBesideItsTip(GameTestHelper helper) {
        sweepSetup();
        spinBesideWalls(helper, new BlockPos(7_000, 200, 16_200), 30, 900.0);
    }

    /**
     * A beam {@code 2 * half + 1} iron blocks long along x through each of {@link #SPIN_WALLS}' spots from {@code first} (100 apart along
     * x), spun at {@code degrees} a second about +y, so its +x half sweeps toward -z, with a bedrock wall 3 high from 9 blocks out to 4 past
     * its tip, {@code SPIN_WALLS} blocks off its -z face. Read from its watched history ({@link ShipWatch}), every tick of its first 10:
     * no point of its middle line 10 or more blocks out along x may be past the wall's far face, and at the end it may not keep, nor turn
     * back the other way with, more than {@link #SPIN_BACK} of its spin (the turn stop is a dead stop: no bounce). Then the test passes.
     */
    private static void spinBesideWalls(GameTestHelper helper, BlockPos first, int half, double degrees) {
        ServerLevel space = space(helper);
        int[] done = {0};
        StringBuilder passed = new StringBuilder();
        for (int i = 0; i < SPIN_WALLS.length; i++) {
            int wallOff = SPIN_WALLS[i];
            BlockPos pos = first.east(100 * i);
            TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-half - 6, -3, -half - 6), pos.offset(half + 6, 3, half + 6))) {
                    if (!space.getBlockState(at).isAir()) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                for (int dx = -half; dx <= half; dx++) {
                    space.setBlock(pos.east(dx), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                var gathered = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
                dev.ryanhcode.sable.sublevel.ServerSubLevel beam = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(),
                        gathered.boundingBox());
                beam.setName("vr_test_spin_" + pos.getX() + "_" + pos.getZ());
                java.util.List<BlockPos> wall = new java.util.ArrayList<>();
                helper.runAfterDelay(10, () -> {
                    for (int dx = 9; dx <= half + 4; dx++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            BlockPos at = pos.offset(dx, dy, -wallOff);
                            space.setBlock(at, Blocks.BEDROCK.defaultBlockState(), 2);
                            wall.add(at);
                        }
                    }
                    // Its middle line from its centre of mass, in its own frame, while it is still at rest.
                    Vec3 centre = com.voidreclaimer.ship.motion.ShipHistory.centreOfMass(beam);
                    Quaterniond back = new Quaterniond(beam.logicalPose().orientation()).invert();
                    java.util.List<Vector3d> line = new java.util.ArrayList<>();
                    for (double along = -half - 0.5; along <= half + 0.5; along += 0.5) {
                        Vec3 at = Vec3.atCenterOf(pos).add(along, 0, 0).subtract(centre);
                        line.add(back.transform(new Vector3d(at.x, at.y, at.z)));
                    }
                    ShipWatch watch = ShipWatch.of(beam, space.getGameTime());
                    ShipSpeed.spin(beam, new Vec3(0, degrees, 0));
                    helper.runAfterDelay(10, () -> {
                        java.util.List<com.voidreclaimer.api.ship.ShipSample> samples = watch.samples();
                        watch.close();
                        // Past the wall: a point of its middle line beyond the wall's far face by its own half thickness, where the wall stands.
                        double far = pos.getZ() - wallOff;
                        double deepest = Double.NEGATIVE_INFINITY;
                        // The turn stop is a dead stop, no bounce: it takes the turn into the wall off (without it the beam stayed held at
                        // the wall, still spinning, step after step) and never sets the beam turning back the other way.
                        double reversed = 0.0;
                        double spun = Math.toRadians(degrees);
                        for (var sample : samples) {
                            reversed = Math.max(reversed, -sample.angular().y / spun);
                            for (Vector3d offset : line) {
                                Vector3d at = sample.orientation().transform(new Vector3d(offset)).add(sample.centreOfMass().x, sample.centreOfMass().y,
                                        sample.centreOfMass().z);
                                if (at.x >= pos.getX() + 10 && at.x <= pos.getX() + half + 5) {
                                    deepest = Math.max(deepest, far - at.z - 0.5);
                                }
                            }
                        }
                        double kept = samples.isEmpty() ? 1.0 : Math.abs(samples.get(samples.size() - 1).angular().y) / spun;
                        if (deepest > 0.0 || samples.size() < 8 || reversed > SPIN_BACK || kept > SPIN_BACK) {
                            passed.append(String.format(Locale.ROOT, " wall %d off: %.2f past its far face in %d ticks read, turned back at %.2f of its spin, "
                                    + "kept %.2f of it;", wallOff, deepest, samples.size(), reversed, kept));
                        }
                        // n1117a-sweep-turn-lines: the turn stop is in the sweep's trace, taking the spin about y down and its energy with it.
                        var traced = com.voidreclaimer.ship.motion.ShipSweeper.trace(beam);
                        var turns = traced == null ? java.util.List.<com.voidreclaimer.debug.SweepTrace.Turned>of() : traced.steps().stream()
                                .flatMap(step -> step.events.stream()).filter(event -> event instanceof com.voidreclaimer.debug.SweepTrace.Turned)
                                .map(event -> (com.voidreclaimer.debug.SweepTrace.Turned) event).toList();
                        if (turns.isEmpty() || !turns.stream().allMatch(turn -> turn.with().equals("the world") && turn.y() < 0.0 && turn.closing() > 0.0
                                && turn.energyAfter() < turn.energyBefore())) {
                            passed.append(String.format(Locale.ROOT, " wall %d off: its trace holds %d turn stops, %s;", wallOff, turns.size(), turns));
                        }
                        var sweeps = com.voidreclaimer.ship.motion.ShipSweeper.sweeps(beam);
                        VoidReclaimer.LOGGER.info("SPINWALL {}", String.format(Locale.ROOT, "%d long at %.0f deg/s, wall %d off, %d steps a tick, %d ticks read: "
                                        + "at most %.2f past its far face, turned back at %.3f of its spin, kept %.3f of it; swept %s", 2 * half + 1, degrees,
                                wallOff, com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), samples.size(), deepest, reversed, kept,
                                sweeps == null ? "never" : sweeps.fastSteps + " fast steps, " + sweeps.swept + " slowed, " + sweeps.stopped + " stopped"));
                        if (!beam.isRemoved()) {
                            dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(beam,
                                    dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                        }
                        for (BlockPos at : wall) {
                            space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                        }
                        if (++done[0] == SPIN_WALLS.length) {
                            helper.assertTrue(passed.isEmpty(), "a spinning deck passed a wall, kept its turn into it, bounced back or left no turn stop in its trace:" + passed);
                            helper.succeed();
                        }
                    });
                });
            });
        }
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_sweep_spin")
    public static void afterSpin(ServerLevel level) {
        sweepRestore();
    }

    /** Without it every batch after this one ran with crashes breaking nothing: `CrashGameTests.aRamShattersRock` failed after it (2026-11-16). */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_throws")
    public static void afterThrows(ServerLevel level) {
        sweepRestore();
    }
}
