package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.HeavyShips;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.station.StationGoggles;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a station's count costs (2026-12-01, {@code station-count-walks-whole-plot}): each Station Core and Anchor counts its station's
 * blocks for its goggles every ten seconds, and the count walked every cell of each plot chunk's box. A hollow box of iron
 * {@value #SIZE} blocks square and {@value #HEIGHT} tall, about 36,000 blocks (under the 50,000 a Core allows, and mostly air inside), is
 * counted as the goggles count it, timed directly. Logged as {@code BENCH <case>:} lines in {@code build/gametest-main.log}. Runs only
 * when named: {@code tools/gametest.sh main aTallHollowStationCountBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationCountBench {
    private static final int SIZE = 96;
    private static final int HEIGHT = 48;

    private StationCountBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_station_count")
    public static void aTallHollowStationCountBench(GameTestHelper helper) {
        String name = "station count";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(641_000, 150, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 4);
        TickCostBench.untilTicking(helper, space, List.of(at), 0, () -> {
            HeavyShips.removeAll(space);
            ShipCostBench.clear(space, at.offset(0, HEIGHT / 2, 0), SIZE / 2 + 2, HEIGHT / 2 + 2, SIZE / 2 + 2);
            ServerSubLevel ship = hollowBox(space, at);
            Runnable tidy = () -> {
                HeavyShips.removeAll(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            helper.runAfterDelay(20, () -> {
                int blocks = StationGoggles.count(space, ship);
                double[] count = TickCostBench.time(20, () -> StationGoggles.count(space, ship));
                TickCostBench.log(name, String.format(Locale.ROOT, "%d blocks in a hollow box %d square and %d tall; the goggles' count: %.3f ms mean, %.3f ms worst",
                        blocks, SIZE, HEIGHT, count[0], count[1]));
                tidy.run();
                helper.succeed();
            });
        });
    }

    /** A hollow box of iron, {@link #SIZE} square and {@link #HEIGHT} tall, made one ship. */
    private static ServerSubLevel hollowBox(ServerLevel level, BlockPos at) {
        int half = SIZE / 2;
        BlockState iron = Blocks.IRON_BLOCK.defaultBlockState();
        for (int x = -half; x < half; x++) {
            for (int z = -half; z < half; z++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (y == 0 || y == HEIGHT - 1 || x == -half || x == half - 1 || z == -half || z == half - 1) {
                        level.setBlock(at.offset(x, y, z), iron, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        BlockPos seed = at.offset(-half, 0, -half);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(seed, level, 60_000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, seed, gathered.blocks(), gathered.boundingBox());
        if (ship == null) {
            throw new IllegalStateException("Sable would not assemble the hollow box at " + seed);
        }
        ship.setName(HeavyShips.PREFIX + "hollow station");
        return ship;
    }
}
