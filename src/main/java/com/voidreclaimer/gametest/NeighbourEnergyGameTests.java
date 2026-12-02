package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.NeighbourEnergy;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Solar Panel and a Wired Plate keep each neighbour's energy handle between ticks ({@link NeighbourEnergy}, row
 * {@code n1201d-perf-energy-capcache}). Each test, inside one refresh window: a Charging Pad put down beside the block after it has looked
 * at that side is fed, a broken pad is fed no more, a pad put back is fed; then a pad swapped in with nothing told (as a mod that forgets to
 * invalidate would leave it) is not fed at once, which shows the cache is in use, and is fed once the caches are built afresh.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NeighbourEnergyGameTests {
    private NeighbourEnergyGameTests() {}

    private static final BlockPos PANEL = new BlockPos(343_300, 80, 8);
    private static final BlockPos PLATE = new BlockPos(343_500, 80, 8);
    /** Ticks between the steps: two of a plate's 4-tick steps. */
    private static final int STEP = 8;
    /** How far off the next rebuild has to be when the steps start, so they all fall in one window. */
    private static final int WINDOW = 60;

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPanelFeedsAPadPutDownBrokenAndPutBackBesideIt(GameTestHelper helper) {
        NaniteGameTests.inLoadedArea(helper, PANEL, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarPanelBlockEntity panel = place(level, PANEL, ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            new Run(helper, level, PANEL, PANEL.east(), panel::neighbourEnergy, () -> { }).tick();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWiredPlateFeedsAPadPutDownBrokenAndPutBackBesideIt(GameTestHelper helper) {
        NaniteGameTests.inLoadedArea(helper, PLATE, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WiredPlateBlockEntity plate = place(level, PLATE, ModBlocks.WIRED_HULL_PLATE.get(), WiredPlateBlockEntity.class);
            // Kept full, so it always has power to hand on.
            Runnable feed = () -> plate.changeStored(plate.energyCapacity() - plate.storedEnergy());
            feed.run();
            new Run(helper, level, PLATE, PLATE.east(), plate::neighbourEnergy, feed).tick();
        });
    }

    private static <T> T place(ServerLevel level, BlockPos pos, Block block, Class<T> type) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        return type.cast(level.getBlockEntity(pos));
    }

    /** The steps, one tick at a time; each tick asks for the next with a new task. */
    private static final class Run {
        private final GameTestHelper helper;
        private final ServerLevel level;
        private final BlockPos source;
        private final BlockPos at;
        private final Supplier<NeighbourEnergy> cache;
        private final Runnable feed;
        private int phase;
        private long since;
        private long rebuildAt;
        private ChargingPadBlockEntity first;
        private ChargingPadBlockEntity second;
        private ChargingPadBlockEntity hidden;
        private int firstWhenBroken;

        Run(GameTestHelper helper, ServerLevel level, BlockPos source, BlockPos at, Supplier<NeighbourEnergy> cache, Runnable feed) {
            this.helper = helper;
            this.level = level;
            this.source = source;
            this.at = at;
            this.cache = cache;
            this.feed = feed;
        }

        void tick() {
            feed.run();
            long now = level.getGameTime();
            boolean stepDone = now - since >= STEP;
            switch (phase) {
                case 0 -> {
                    // Wait until it has looked at its sides (the east one empty) and its next rebuild is far enough off.
                    NeighbourEnergy neighbours = cache.get();
                    if (neighbours.built() && neighbours.rebuildAt() - now >= WINDOW) {
                        rebuildAt = neighbours.rebuildAt();
                        first = place(level, at, ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
                        next(now);
                    }
                }
                case 1 -> {
                    if (stepDone) {
                        helper.assertTrue(first.storedEnergy() > 0,
                                "a pad put down beside it after it had looked at that side got nothing: the cache kept the empty side");
                        firstWhenBroken = first.storedEnergy();
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        next(now);
                    }
                }
                case 2 -> {
                    if (stepDone) {
                        helper.assertTrue(first.storedEnergy() == firstWhenBroken, "a broken pad was still fed: it held " + firstWhenBroken
                                + " FE when broken and " + first.storedEnergy() + " now");
                        second = place(level, at, ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
                        next(now);
                    }
                }
                case 3 -> {
                    if (stepDone) {
                        helper.assertTrue(second.storedEnergy() > 0, "a pad put back where the broken one stood got nothing");
                        helper.assertTrue(first.storedEnergy() == firstWhenBroken, "the broken pad was fed again: " + first.storedEnergy());
                        helper.assertTrue(cache.get().rebuildAt() == rebuildAt,
                                "the caches were built afresh during the steps, so they prove nothing: due " + rebuildAt + ", now " + cache.get().rebuildAt());
                        // A pad swapped in with nobody told, as another mod that forgets to invalidate its capability would leave it.
                        hidden = new ChargingPadBlockEntity(at, level.getBlockState(at));
                        hidden.setLevel(level);
                        level.getChunkAt(at).getBlockEntities().put(at.immutable(), hidden);
                        next(now);
                    }
                }
                case 4 -> {
                    if (stepDone) {
                        helper.assertTrue(hidden.storedEnergy() == 0,
                                "a pad swapped in with nobody told was fed at once (" + hidden.storedEnergy() + " FE): no cache is in use");
                        next(now);
                    }
                }
                case 5 -> {
                    if (now >= rebuildAt + STEP) {
                        helper.assertTrue(hidden.storedEnergy() > 0, "the caches were built afresh at " + rebuildAt + " and the swapped-in pad still got nothing at "
                                + now + ": a stale handle outlived the refresh");
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(source, Blocks.AIR.defaultBlockState(), 3);
                        helper.succeed();
                        return;
                    }
                }
                default -> throw new IllegalStateException("phase " + phase);
            }
            helper.runAfterDelay(1, () -> tick());
        }

        private void next(long now) {
            phase++;
            since = now;
        }
    }
}
