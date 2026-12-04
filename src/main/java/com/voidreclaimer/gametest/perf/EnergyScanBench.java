package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What the power blocks' looks at their neighbours cost (2026-12-01, {@code energy-neighbour-scans-every-tick}): a Solar Panel shares with
 * the panels it touches and then asks each side for something that takes power, every tick, and a Wired Plate looks at each side's block
 * on its step. A layer of {@value #LAYER} x {@value #LAYER} panels with a Hull Battery under a corner, and a sheet of {@value #PLATES_X}
 * x {@value #PLATES_Z} Wired Hull Plates, each full: every block's own tick is run, timed directly (at a tick that is not a panel's
 * look at its light), then the level is watched for {@link TickCostBench}'s window. Logged as {@code BENCH <case>:} lines in
 * {@code build/gametest-main.log}; compare the whole tick with {@code quietSpaceBench}'s from the same run. Runs only when named:
 * {@code tools/gametest.sh main quietSpaceBench,aLayerOfSolarPanelsBench,aSheetOfWiredPlatesBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnergyScanBench {
    private static final int LAYER = 16;
    private static final int PLATES_X = 40;
    private static final int PLATES_Z = 50;

    private EnergyScanBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_panel_layer")
    public static void aLayerOfSolarPanelsBench(GameTestHelper helper) {
        String name = "a layer of solar panels";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(643_000, 64, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 2);
        TickCostBench.untilTicking(helper, space, List.of(at, at.offset(LAYER - 1, 0, LAYER - 1)), 0, () -> {
            ShipCostBench.clear(space, at.offset(LAYER / 2, 0, LAYER / 2), LAYER / 2 + 2, 3, LAYER / 2 + 2);
            List<BlockPos> panels = new ArrayList<>();
            for (int i = 0; i < LAYER * LAYER; i++) {
                BlockPos pos = at.offset(i % LAYER, 0, i / LAYER);
                space.setBlock(pos, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
                panels.add(pos);
            }
            BlockPos battery = at.below();
            space.setBlock(battery, ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
            Runnable tidy = () -> {
                panels.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                space.setBlock(battery, Blocks.AIR.defaultBlockState(), 3);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            // The panels fill in the sun for a few seconds first, so each has power to hand on.
            helper.runAfterDelay(100, () -> offLook(helper, space, () -> {
                List<Runnable> ticks = tickers(space, panels);
                double[] all = TickCostBench.time(50, () -> ticks.forEach(Runnable::run));
                TickCostBench.log(name, String.format(Locale.ROOT, "%d panels and a Hull Battery under a corner; a tick of every panel: %.4f ms mean, %.4f ms worst (%.3f us a panel)",
                        panels.size(), all[0], all[1], all[0] * 1000.0 / panels.size()));
                TickCostBench.window(helper, space, name, () -> {
                    tidy.run();
                    helper.succeed();
                });
            }));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_plate_sheet")
    public static void aSheetOfWiredPlatesBench(GameTestHelper helper) {
        String name = "a sheet of wired plates";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(644_000, 64, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 4);
        TickCostBench.untilTicking(helper, space, List.of(at, at.offset(PLATES_X - 1, 0, PLATES_Z - 1)), 0, () -> {
            ShipCostBench.clear(space, at.offset(PLATES_X / 2, 0, PLATES_Z / 2), PLATES_X / 2 + 2, 3, PLATES_Z / 2 + 2);
            List<BlockPos> plates = new ArrayList<>();
            for (int i = 0; i < PLATES_X * PLATES_Z; i++) {
                BlockPos pos = at.offset(i % PLATES_X, 0, i / PLATES_X);
                space.setBlock(pos, ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                if (space.getBlockEntity(pos) instanceof WiredPlateBlockEntity plate) {
                    plate.energy().receiveEnergy(plate.energyCapacity(), false);
                }
                plates.add(pos);
            }
            Runnable tidy = () -> {
                plates.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            helper.runAfterDelay(20, () -> {
                List<Runnable> ticks = tickers(space, plates);
                double[] all = TickCostBench.time(50, () -> ticks.forEach(Runnable::run));
                TickCostBench.log(name, String.format(Locale.ROOT, "%d plates, each full; a tick of every plate (a quarter step each tick): %.4f ms mean, %.4f ms worst (%.3f us a plate)",
                        plates.size(), all[0], all[1], all[0] * 1000.0 / plates.size()));
                TickCostBench.window(helper, space, name, () -> {
                    tidy.run();
                    helper.succeed();
                });
            });
        });
    }

    /** Runs {@code then} at the next tick that is not a once-a-second look, so a timing within one tick never reads the light. */
    public static void offLook(GameTestHelper helper, ServerLevel space, Runnable then) {
        if (space.getGameTime() % 20 == 0) {
            helper.runAfterDelay(1, () -> offLook(helper, space, then));
        } else {
            then.run();
        }
    }

    /** Each block's own server tick at {@code places}, as the level runs it. */
    public static List<Runnable> tickers(ServerLevel level, List<BlockPos> places) {
        List<Runnable> ticks = new ArrayList<>();
        for (BlockPos pos : places) {
            BlockState state = level.getBlockState(pos);
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity != null) {
                ticks.add(ticker(level, pos, state, entity, entity.getType()));
            }
        }
        return ticks;
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> Runnable ticker(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, BlockEntityType<T> type) {
        BlockEntityTicker<T> ticker = state.getTicker(level, type);
        return ticker == null ? () -> {} : () -> ticker.tick(level, pos, state, (T) entity);
    }
}
