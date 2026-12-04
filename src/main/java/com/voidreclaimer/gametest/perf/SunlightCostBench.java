package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.machine.Sunlight;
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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What the world's sunlight blocks cost (2026-12-01, {@code sunlight-ray-to-build-top}): a Solar Panel, Solar Tracker, Greenhouse or Backup
 * Core in the world looks for a ship's hull over it once a second ({@code Ships.hullOverhead}), and that look ran from the block to the
 * build top, some 2,000 cells in deep space. A hundred panels in the world, at the spawn's height under open sky, are timed at their
 * look directly, then watched for {@link TickCostBench}'s window: the window's worst tick shows the second's spike. Logged as
 * {@code BENCH <case>:} lines in {@code build/gametest-main.log}; compare the whole tick with {@code quietSpaceBench}'s from the same run.
 * Runs only when named: {@code tools/gametest.sh main quietSpaceBench,aHundredSolarPanelsBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SunlightCostBench {
    /** Panels along each side of the square. */
    private static final int SIDE = 10;

    private SunlightCostBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_sunlight")
    public static void aHundredSolarPanelsBench(GameTestHelper helper) {
        String name = "a hundred solar panels";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(640_000, 64, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 2);
        TickCostBench.untilTicking(helper, space, List.of(at, at.offset(SIDE - 1, 0, SIDE - 1)), 0, () -> {
            ShipCostBench.clear(space, at.offset(SIDE / 2, 0, SIDE / 2), SIDE, 4, SIDE);
            List<BlockPos> panels = new ArrayList<>();
            for (int i = 0; i < SIDE * SIDE; i++) {
                BlockPos pos = at.offset(i % SIDE, 0, i / SIDE);
                space.setBlock(pos, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
                panels.add(pos);
            }
            Runnable tidy = () -> {
                panels.forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            // Each panel's first tick reads its light.
            helper.runAfterDelay(25, () -> {
                long lit = panels.stream().filter(pos -> Sunlight.at(space, pos) > 0).count();
                if (lit < panels.size() / 2) {
                    tidy.run();
                    helper.fail("only " + lit + " of the " + panels.size() + " panels see the sun, so their looks are not measured");
                    return;
                }
                double[] looks = TickCostBench.time(20, () -> panels.forEach(pos -> Sunlight.at(space, pos)));
                TickCostBench.log(name, String.format(Locale.ROOT, "%d of %d panels in the sun; a look at each of them: %.4f ms mean, %.4f ms worst (%.2f us a look)",
                        lit, panels.size(), looks[0], looks[1], looks[0] * 1000.0 / panels.size()));
                TickCostBench.window(helper, space, name, () -> {
                    tidy.run();
                    helper.succeed();
                });
            });
        });
    }
}
