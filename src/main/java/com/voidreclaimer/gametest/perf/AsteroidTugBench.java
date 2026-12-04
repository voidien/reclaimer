package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidTugBlock;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.debug.ShipCost;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipHistory;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Asteroid Tug with bigger rocks (the owner's answers of 2026-11-02: "up to about 500 blocks, then test bigger"). A tug on a small
 * ship (27 iron blocks and the tug) grabs a cube of rock of 512 to 8,000 blocks, with {@code asteroids.tugMostBlocks} raised for the run,
 * and the two are set drifting together for {@link ShipCost.Window#SIZE} ticks. Each size is logged as a {@code TUGBENCH} line: how long
 * the grab took (the fill, and making the rock a ship), the tick and Sable's physics over the drift, how far the rock went, how far it
 * slipped on the ship from where the joint holds it, and whether the joint still holds. Measures, checks only that the grab worked: runs
 * only when named, {@code tools/gametest.sh main bigRockTowBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AsteroidTugBench {
    private static final BlockPos AREA = new BlockPos(296_000, 230, 3_000);
    /** The rocks' sides: 512, 1,000, 2,197, 4,096 and 8,000 blocks. */
    private static final int[] SIDES = {8, 10, 13, 16, 20};
    private static final int SETTLE = 20;
    /** Ticks after the grab before the drift: speeds set in the tick a Sable joint is made are lost (found in tug PR 4's test). */
    private static final int JOINED = 5;
    /** How fast the ship and its rock drift, in blocks a second. */
    private static final double SPEED = 2.0;
    /** Five sizes, each built, grabbed and watched; an annotation needs a constant, so not {@code SIDES.length}. */
    private static final int TIMEOUT = 5 * (10 + JOINED + SETTLE + ShipCost.Window.SIZE + 5) + 200;

    private AsteroidTugBench() {}

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_tug")
    public static void bigRockTowBench(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Config.TUG_MOST_BLOCKS.set(100_000);
        ShipSpeedLimitGameTests.sweepSetup();
        next(helper, space, 0);
    }

    /** After the batch, pass or fail: a bench that stopped half way left the tug's cap at 100,000 and the sweep's settings for the rest of the run. */
    @AfterBatch(batch = "bench_tug")
    public static void afterBench(ServerLevel level) {
        Config.TUG_MOST_BLOCKS.set(Config.TUG_MOST_BLOCKS.getDefault());
        ShipSpeedLimitGameTests.sweepRestore();
    }

    private static void next(GameTestHelper helper, ServerLevel space, int index) {
        if (index == SIDES.length) {
            helper.succeed();
            return;
        }
        int side = SIDES[index];
        BlockPos pos = AREA.offset(index * 96, 0, 0);
        List<ChunkPos> held = hold(space, pos, 3);
        helper.runAfterDelay(10, () -> {
            int half = side / 2;
            clear(space, pos.offset(-5, -half - 2, -half - 2), pos.offset(side + 3, side - half + 2, side - half + 2));
            // The ship first, so its assembly doesn't take the rock in: a 3 x 3 x 3 iron block west of the tug, which faces east.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -1, -1), pos.offset(-1, 1, 1))) {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(pos, ModBlocks.ASTEROID_TUG.get().defaultBlockState().setValue(AsteroidTugBlock.FACING, Direction.EAST), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
            helper.assertTrue(ship != null, "the tug's ship was not made");
            ship.setName("vr_test_tow_bench");
            AsteroidTugBlockEntity tug = null;
            for (BlockPos at : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(at) instanceof AsteroidTugBlockEntity found) {
                    tug = found;
                }
            }
            helper.assertTrue(tug != null, "no tug aboard the ship");
            // The rock: a cube east of the tug's face, its middle on the tug's line.
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(1, -half, -half), pos.offset(side, side - 1 - half, side - 1 - half))) {
                space.setBlock(at, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 2);
            }
            int blocks = side * side * side;
            long start = System.nanoTime();
            AsteroidTugBlockEntity.Status grabbed = tug.grab();
            double grabMs = (System.nanoTime() - start) / 1.0E6;
            helper.assertTrue(grabbed == AsteroidTugBlockEntity.Status.HOLDING && tug.heldBlocks() == blocks,
                    "the grab of " + blocks + " blocks: " + grabbed + ", " + tug.heldBlocks() + " blocks");
            ServerSubLevel rock = SubLevelContainer.getContainer(space).getSubLevel(tug.rock()) instanceof ServerSubLevel found ? found : null;
            helper.assertTrue(rock != null, "the rock of " + blocks + " blocks is no ship");
            AsteroidTugBlockEntity holder = tug;
            helper.runAfterDelay(JOINED, () -> {
            Vec3 drift = new Vec3(0.0, 0.0, SPEED);
            ShipSpeed.set(ship, drift);
            ShipSpeed.set(rock, drift);
            Vec3 heldAt = onShip(ship, rock);
            Vec3 rockFrom = ShipHistory.centreOfMass(rock);
            helper.runAfterDelay(SETTLE + ShipCost.Window.SIZE, () -> {
                ShipCost.Summary cost = ShipCost.summary();
                double moved = ShipHistory.centreOfMass(rock).subtract(rockFrom).z;
                double slipped = onShip(ship, rock).distanceTo(heldAt);
                VoidReclaimer.LOGGER.info(String.format(Locale.ROOT,
                        "TUGBENCH %d blocks: grab %.1f ms; drifting at %.1f b/s, over %d ticks: tick %.2f ms mean, %.2f max; Sable physics %.2f ms mean, %.2f max; the rock went %.2f blocks and slipped %.3f on the ship; the joint %s",
                        blocks, grabMs, SPEED, cost.ticks(), cost.tickMean(), cost.tickMax(), cost.physicsMean(), cost.physicsMax(), moved, slipped,
                        holder.jointHolds() ? "holds" : "is gone"));
                holder.release();
                SubLevelContainer ships = SubLevelContainer.getContainer(space);
                ships.removeSubLevel(rock, SubLevelRemovalReason.REMOVED);
                ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                next(helper, space, index + 1);
            });
            });
        });
    }

    /** Where the rock's centre of mass is on the ship. */
    private static Vec3 onShip(ServerSubLevel ship, ServerSubLevel rock) {
        return ship.logicalPose().transformPositionInverse(ShipHistory.centreOfMass(rock));
    }

    private static List<ChunkPos> hold(ServerLevel space, BlockPos at, int radius) {
        List<ChunkPos> held = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ChunkPos chunk = new ChunkPos((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
                space.setChunkForced(chunk.x, chunk.z, true);
                held.add(chunk);
            }
        }
        return held;
    }

    private static void clear(ServerLevel space, BlockPos from, BlockPos to) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!space.getBlockState(pos).isAir()) {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
