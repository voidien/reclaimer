package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.HeavyShips;
import com.voidreclaimer.debug.ShipCost;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The ship-cost spike's measurements: each of {@link HeavyShips}'s worst cases alone, nothing at all, and every case at once, each in a
 * batch of its own so they run one after another. Each settles for {@link #SETTLE} ticks, then fills the readout's window and logs it as
 * {@code BENCH <name>: ...}. Benchmarks run only when asked: {@code tools/gametest.sh main bench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipCostBench {
    private static final int SETTLE = 60;
    private static final int TIMEOUT = SETTLE + ShipCost.Window.SIZE + 400;

    private ShipCostBench() {}

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_0_quiet")
    public static void quietSpaceBench(GameTestHelper helper) {
        run(helper, "quiet", new BlockPos(293_000, 230, 3_000), List.of());
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_1_station")
    public static void aBigStationBench(GameTestHelper helper) {
        run(helper, "station", new BlockPos(294_000, 230, 3_000), List.of(HeavyShips.Case.STATION));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_2_rocks")
    public static void aRockFieldBench(GameTestHelper helper) {
        run(helper, "rocks", new BlockPos(295_000, 230, 3_000), List.of(HeavyShips.Case.ROCKS));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_3_shuttle")
    public static void aShuttleThroughAFrameBench(GameTestHelper helper) {
        run(helper, "shuttle", new BlockPos(296_000, 230, 3_000), List.of(HeavyShips.Case.SHUTTLE));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_4_machines")
    public static void aStationWithMachinesBench(GameTestHelper helper) {
        run(helper, "machines", new BlockPos(297_000, 230, 3_000), List.of(HeavyShips.Case.MACHINES));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_5_all")
    public static void everyHeavyCaseBench(GameTestHelper helper) {
        run(helper, "all", new BlockPos(298_000, 230, 3_000), List.of(HeavyShips.Case.values()));
    }

    /** How the cost grows: rock fields of 10 to 160 pieces, and stations 24 to 96 blocks across. */
    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_10")
    public static void tenRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 10", new BlockPos(299_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(299_000, 230, 3_000), 10));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_20")
    public static void twentyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 20", new BlockPos(300_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(300_000, 230, 3_000), 20));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_80")
    public static void eightyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 80", new BlockPos(301_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(301_000, 230, 3_000), 80));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_6_rocks_160")
    public static void aHundredAndSixtyRocksBench(GameTestHelper helper) {
        scaled(helper, "rocks 160", new BlockPos(302_000, 230, 3_000), level -> HeavyShips.rocks(level, new BlockPos(302_000, 230, 3_000), 160));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_7_station_24")
    public static void aSmallStationBench(GameTestHelper helper) {
        scaled(helper, "station 24", new BlockPos(303_000, 230, 3_000), level -> List.of(HeavyShips.station(level, new BlockPos(303_000, 230, 3_000), 24)));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "bench_7_station_96")
    public static void aHugeStationBench(GameTestHelper helper) {
        scaled(helper, "station 96", new BlockPos(304_000, 230, 3_000), level -> List.of(HeavyShips.station(level, new BlockPos(304_000, 230, 3_000), 96)));
    }

    private static void scaled(GameTestHelper helper, String name, BlockPos at, java.util.function.Function<ServerLevel, List<?>> build) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = hold(space, at, 5);
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            clear(space, at, 60, 16, 70);
            build.apply(space);
            measure(helper, space, name, held);
        });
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

    private static void clear(ServerLevel space, BlockPos at, int x, int y, int z) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-x, -y, -z), at.offset(x, y, z))) {
            if (!space.getBlockState(pos).isAir()) {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static void measure(GameTestHelper helper, ServerLevel space, String name, List<ChunkPos> held) {
        helper.runAfterDelay(SETTLE + ShipCost.Window.SIZE, () -> {
            for (String line : ShipCost.lines(space.getServer())) {
                VoidReclaimer.LOGGER.info("BENCH {}: {}", name, line);
            }
            HeavyShips.removeAll(space);
            held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            helper.succeed();
        });
    }

    private static void run(GameTestHelper helper, String name, BlockPos origin, List<HeavyShips.Case> cases) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        List<ChunkPos> held = new ArrayList<>();
        for (HeavyShips.Case which : cases.isEmpty() ? List.<HeavyShips.Case>of() : cases) {
            BlockPos at = HeavyShips.spot(origin, which);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    ChunkPos chunk = new ChunkPos((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz);
                    space.setChunkForced(chunk.x, chunk.z, true);
                    held.add(chunk);
                }
            }
        }
        helper.runAfterDelay(10, () -> {
            HeavyShips.removeAll(space);
            for (HeavyShips.Case which : cases) {
                BlockPos at = HeavyShips.spot(origin, which);
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-30, -12, -32), at.offset(30, 12, 32))) {
                    if (!space.getBlockState(pos).isAir()) {
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                HeavyShips.build(space, at, which);
            }
            helper.runAfterDelay(SETTLE + ShipCost.Window.SIZE, () -> {
                for (String line : ShipCost.lines(space.getServer())) {
                    VoidReclaimer.LOGGER.info("BENCH {}: {}", name, line);
                }
                HeavyShips.removeAll(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
                helper.succeed();
            });
        });
    }
}
