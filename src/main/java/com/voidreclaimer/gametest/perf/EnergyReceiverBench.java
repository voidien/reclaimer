package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.NeighbourEnergy;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a power block's look at a neighbour that takes energy costs (2026-12-02, row {@code n1201d-bench-energy-receivers}): the case
 * {@link NeighbourEnergy}'s cache was built for, which {@link EnergyScanBench} (only air and their own kind beside each block) never
 * measures. Each case is a layer of power blocks over a layer of blocks that take energy, one under each: a 16 x 16 layer of Solar
 * Panels over Charging Pads, a 40 x 50 sheet of full Wired Hull Plates over Hull Lamps, and the same sheet of full Hull Batteries over
 * Hull Lamps (row {@code n1201d-hull-battery-capcache}).
 *
 * <p>Each of {@value #ROUNDS} rounds logs, all timed directly, 50 runs after a warm-up ({@link BenchWarm}): every top block's own server tick (at a tick that is
 * not a panel's look at its light); one look down from each top block through a {@link NeighbourEnergy} of the bench's own (the cache, as
 * the blocks ask it); and the same look straight from the level ({@code level.getCapability}, as they asked before the cache). The two
 * looks come from the same run, so their ratio needs no second build; the tick of every block is what to compare between a build with the
 * cache and one without. Then the level is watched for {@link TickCostBench}'s window. Logged as {@code BENCH <case>:} lines in
 * {@code build/gametest-main.log}; compare the whole tick with {@code quietSpaceBench}'s from the same run. Checks only that every block
 * underneath hands the one over it an energy handle. Runs only when named:
 * {@code tools/gametest.sh main quietSpaceBench,solarPanelsOverChargingPadsBench,wiredPlatesOverHullLampsBench,hullBatteriesOverHullLampsBench}.
 *
 * <p>A further case is one more {@link Layers} and one more method: {@link #twoLayers} needs nothing of the top block but a server tick and
 * its energy capability's neighbour below.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnergyReceiverBench {
    /** Rounds of the three timings in one run, so one run shows its own spread. */
    private static final int ROUNDS = 3;

    private EnergyReceiverBench() {}

    /**
     * One case: {@code x} by {@code z} of {@code top} at {@code at} and eastward and southward, each over one {@code under}; {@code fill}
     * runs on each top block entity as it is placed; the level runs {@code settle} ticks before the timing.
     */
    record Layers(String name, BlockPos at, int x, int z, BlockState top, BlockState under, Consumer<BlockEntity> fill, int settle) {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_12_panels_pads")
    public static void solarPanelsOverChargingPadsBench(GameTestHelper helper) {
        // The panels fill in the sun for a few seconds first, so each has power to hand on.
        twoLayers(helper, new Layers("solar panels over charging pads", new BlockPos(645_000, 64, 31_000), 16, 16,
                ModBlocks.SOLAR_PANEL.get().defaultBlockState(), ModBlocks.CHARGING_PAD.get().defaultBlockState(), entity -> {}, 100));
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_12_plates_lamps")
    public static void wiredPlatesOverHullLampsBench(GameTestHelper helper) {
        twoLayers(helper, new Layers("wired plates over hull lamps", new BlockPos(646_000, 64, 31_000), 40, 50,
                ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), ModBlocks.HULL_LAMP.get().defaultBlockState(), entity -> {
                    if (entity instanceof WiredPlateBlockEntity plate) {
                        plate.energy().receiveEnergy(plate.energyCapacity(), false);
                    }
                }, 20));
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_12_batteries_lamps")
    public static void hullBatteriesOverHullLampsBench(GameTestHelper helper) {
        // Full, so each hands its lamp power every tick and evens with its full neighbours, as a charged vessel's bank does.
        twoLayers(helper, new Layers("hull batteries over hull lamps", new BlockPos(647_000, 64, 31_000), 40, 50,
                ModBlocks.HULL_BATTERY.get().defaultBlockState(), ModBlocks.HULL_LAMP.get().defaultBlockState(), entity -> {
                    if (entity instanceof HullBatteryBlockEntity battery) {
                        battery.changeStored(battery.energyCapacity());
                    }
                }, 20));
    }

    static void twoLayers(GameTestHelper helper, Layers layers) {
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = layers.at();
        List<ChunkPos> held = ShipCostBench.hold(space, at, Math.max(layers.x(), layers.z()) / 16 + 2);
        TickCostBench.untilTicking(helper, space, List.of(at, at.offset(layers.x() - 1, 0, layers.z() - 1)), 0, () -> {
            ShipCostBench.clear(space, at.offset(layers.x() / 2, 0, layers.z() / 2), layers.x() / 2 + 2, 3, layers.z() / 2 + 2);
            List<BlockPos> tops = new ArrayList<>();
            for (int i = 0; i < layers.x() * layers.z(); i++) {
                BlockPos pos = at.offset(i % layers.x(), 0, i / layers.x());
                space.setBlock(pos.below(), layers.under(), 3);
                space.setBlock(pos, layers.top(), 3);
                BlockEntity entity = space.getBlockEntity(pos);
                if (entity != null) {
                    layers.fill().accept(entity);
                }
                tops.add(pos);
            }
            Runnable tidy = () -> {
                tops.forEach(pos -> {
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
                });
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            helper.runAfterDelay(layers.settle(), () -> EnergyScanBench.offLook(helper, space, () -> {
                long handed = tops.stream()
                        .filter(pos -> space.getCapability(Capabilities.EnergyStorage.BLOCK, pos.below(), Direction.UP) != null).count();
                if (handed < tops.size()) {
                    tidy.run();
                    helper.fail("only " + handed + " of the " + tops.size() + " blocks underneath hand the one over them an energy handle");
                    return;
                }
                measure(space, layers.name(), tops);
                TickCostBench.window(helper, space, layers.name(), () -> {
                    tidy.run();
                    helper.succeed();
                });
            }));
        });
    }

    /** The {@link #ROUNDS} rounds of the three timings, each logged. */
    private static void measure(ServerLevel space, String name, List<BlockPos> tops) {
        List<Runnable> ticks = EnergyScanBench.tickers(space, tops);
        List<NeighbourEnergy> caches = new ArrayList<>();
        for (BlockPos pos : tops) {
            caches.add(new NeighbourEnergy(space.getBlockEntity(pos)));
        }
        int n = tops.size();
        // A count of the handles found, logged, so the looks are never work the JIT could throw away.
        long[] found = {0};
        for (int round = 1; round <= ROUNDS; round++) {
            double[] tick = TickCostBench.time(50, () -> ticks.forEach(Runnable::run));
            double[] cached = TickCostBench.time(50, () -> caches.forEach(cache -> {
                if (cache.get(Direction.DOWN) != null) {
                    found[0]++;
                }
            }));
            double[] straight = TickCostBench.time(50, () -> tops.forEach(pos -> {
                if (space.getCapability(Capabilities.EnergyStorage.BLOCK, pos.below(), Direction.UP) != null) {
                    found[0]++;
                }
            }));
            TickCostBench.log(name, String.format(Locale.ROOT, "round %d of %d, %d blocks: a tick of every block %.4f ms mean, %.4f ms worst (%.3f us a block); "
                    + "a look down at each, through the cache %.4f ms (%.3f us a look), straight %.4f ms (%.3f us a look); %d handles found so far",
                    round, ROUNDS, n, tick[0], tick[1], tick[0] * 1000.0 / n, cached[0], cached[0] * 1000.0 / n, straight[0], straight[0] * 1000.0 / n,
                    found[0]));
        }
    }
}
