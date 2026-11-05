package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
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

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /**
     * Flies a deck straight up at {@code speed}, its one-block side first, toward a one-block plate {@code gap} blocks above its middle,
     * and after a second reports whether it passed through (the plate whole and the deck above it), broke through or stopped.
     */
    private static void flyIntoPlate(GameTestHelper helper, BlockPos pos, double speed, double gap, java.util.function.Consumer<Boolean> passed) {
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, 7, -6), pos.offset(6, 40, 6))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(20, () -> {
                // The deck is set going a fraction of a block lower or higher: where its physics steps fall against the plate.
                RigidBodyHandle handle = RigidBodyHandle.of(deck.ship());
                var pose = deck.ship().logicalPose();
                handle.teleport(new Vector3d(pose.position()).add(0, 12.0 - gap, 0), new Quaterniond(pose.orientation()));
                int plateY = pos.getY() + 12;
                for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                    space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
                }
                // A speed under zero means the limit, read now, once Sable's steps a tick have been counted.
                double going = speed < 0 ? ShipSpeedLimit.limit(space) : speed;
                ShipSpeed.set(deck.ship(), new Vec3(0, going, 0));
                helper.runAfterDelay(20, () -> {
                    double y = deck.ship().isRemoved() ? Double.NaN : deck.world(deck.top()).y;
                    int plate = 0;
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 12, -4), pos.offset(4, 12, 4))) {
                        plate += space.getBlockState(at).is(Blocks.STONE) ? 1 : 0;
                    }
                    boolean through = !Double.isNaN(y) && y > plateY + 1 && plate == 81;
                    String outcome = Double.isNaN(y) ? "ship gone" : through ? "PASSED THROUGH" : y > plateY + 1 ? "broke through" : "stopped";
                    VoidReclaimer.LOGGER.info("SPEEDLIMIT {}", String.format(Locale.ROOT, "%.1f b/s, gap %.2f, %d steps a tick: %s, deck top at %.2f, plate %d of 81",
                            going, gap, com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(space), outcome, y, plate));
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    passed.accept(through);
                });
            });
        });
    }

    private static final double[] BENCH_SPEEDS = {200, 150, 100, 75, 50};
    private static final double[] BENCH_GAPS = {11.0, 11.6, 12.2, 12.8};

    /**
     * Measures, at each speed and four places the steps can fall, whether a thin deck passes through a one-block plate: the worst case for
     * Sable, which checks for contacts at each physics step. Run by name: `tools/gametest.sh main shipSpeedLimitBench`.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = "ship_speed_limit_bench")
    public static void shipSpeedLimitBench(GameTestHelper helper) {
        ShipSpeedLimit.measuring = true;
        benchSpeed(helper, 0);
    }

    /** The configured limit before {@link #aShipAtTheSpeedLimitNeverPassesThroughAThinWall} set it. */
    private static volatile Double limitBefore;

    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_wall")
    public static void restoreTheLimit(ServerLevel level) {
        if (limitBefore != null) {
            Config.SHIP_SPEED_LIMIT.set(limitBefore);
        }
    }

    /** After the batch, so a bench that fails can't leave every ship in the run without a limit. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "ship_speed_limit_bench")
    public static void limitAgain(ServerLevel level) {
        ShipSpeedLimit.measuring = false;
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
     * through. Whatever Sable's steps a tick: the limit follows them.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_speed_limit_wall")
    public static void aShipAtTheSpeedLimitNeverPassesThroughAThinWall(GameTestHelper helper) {
        // The owner's 200 set, so what holds the ship down is Sable's steps, whatever the config file says.
        if (limitBefore == null) {
            limitBefore = Config.SHIP_SPEED_LIMIT.get();
        }
        Config.SHIP_SPEED_LIMIT.set(200.0);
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

    /** A ship sent faster than the limit is cut back to it within a physics step, along the same line, its spin as it was. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_speed_limit")
    public static void aShipIsHeldToTheSpeedLimit(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4_900, 200, 0);
        ServerLevel space = space(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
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
}
