package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.NeighbourEnergy;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.WiredPlateBlockEntity;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.function.IntSupplier;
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
 * A Solar Panel, a Wired Plate and a Hull Battery keep each neighbour's energy handle between ticks ({@link NeighbourEnergy}, rows
 * {@code n1201d-perf-energy-capcache} and, for the battery, {@code n1201d-hull-battery-capcache}). Each test, inside one refresh window: a Charging Pad put down in place of a barrel the block has
 * looked at is fed, a pad swapped back for a barrel is fed no more, a pad put back is fed (a side with no block entity at all is looked up
 * straight, so a barrel, a block entity with no energy, keeps the side on the cache); then a pad swapped in with nothing told (as a mod that
 * forgets to invalidate would leave it) is not fed at once, which shows the cache is in use, and is fed once the caches are built afresh.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NeighbourEnergyGameTests {
    private NeighbourEnergyGameTests() {}

    private static final BlockPos PANEL = new BlockPos(343_300, 80, 8);
    private static final BlockPos PLATE = new BlockPos(343_500, 80, 8);
    private static final BlockPos LAST = new BlockPos(343_700, 80, 8);
    private static final BlockPos BATTERY = new BlockPos(343_900, 80, 8);
    private static final BlockPos BARE_BATTERY = new BlockPos(344_100, 80, 8);
    private static final BlockPos SHORT_BATTERY = new BlockPos(344_300, 80, 8);
    /** Ticks between the steps: two of a plate's 4-tick steps. */
    private static final int STEP = 8;
    /** How far off the next rebuild has to be when the steps start, so they all fall in one window. */
    private static final int WINDOW = 60;

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPanelFeedsAPadPutDownBrokenAndPutBackBesideIt(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, PANEL, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarPanelBlockEntity panel = place(level, PANEL, ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            level.setBlock(PANEL.east(), Blocks.BARREL.defaultBlockState(), 3);
            new Run(helper, level, PANEL, PANEL.east(), panel::neighbourEnergy, () -> { }, null).tick();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWiredPlateFeedsAPadPutDownBrokenAndPutBackBesideIt(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, PLATE, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            WiredPlateBlockEntity plate = place(level, PLATE, ModBlocks.WIRED_HULL_PLATE.get(), WiredPlateBlockEntity.class);
            level.setBlock(PLATE.east(), Blocks.BARREL.defaultBlockState(), 3);
            // Kept full, so it always has power to hand on.
            Runnable feed = () -> plate.changeStored(plate.energyCapacity() - plate.storedEnergy());
            feed.run();
            new Run(helper, level, PLATE, PLATE.east(), plate::neighbourEnergy, feed, null).tick();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHullBatteryFeedsAPadPutDownBrokenAndPutBackBesideIt(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, BATTERY, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HullBatteryBlockEntity battery = place(level, BATTERY, ModBlocks.HULL_BATTERY.get(), HullBatteryBlockEntity.class);
            level.setBlock(BATTERY.east(), Blocks.BARREL.defaultBlockState(), 3);
            // Kept full, so it always has power to hand on.
            Runnable feed = () -> battery.changeStored(battery.energyCapacity() - battery.storedEnergy());
            feed.run();
            new Run(helper, level, BATTERY, BATTERY.east(), battery::neighbourEnergy, feed, battery::transferRate).tick();
        });
    }

    /**
     * A Hull Battery holding less than a tick's worth, with a Charging Pad below it and one to its east, hands all it holds to the pad below
     * and nothing to the east one: the sides are fed in {@link net.minecraft.core.Direction} order (down first, east last), each offered
     * what is left at most the rate, as before the cache (the review of 2026-12-02: a change of side order fails here).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHullBatteryShortOfATicksWorthFeedsTheEarlierSideFirst(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SHORT_BATTERY, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HullBatteryBlockEntity battery = place(level, SHORT_BATTERY, ModBlocks.HULL_BATTERY.get(), HullBatteryBlockEntity.class);
            ChargingPadBlockEntity down = place(level, SHORT_BATTERY.below(), ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
            ChargingPadBlockEntity east = place(level, SHORT_BATTERY.east(), ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
            int rate = battery.transferRate();
            int held = Math.max(1, Math.min(rate / 2, down.energyCapacity()));
            battery.changeStored(held - battery.storedEnergy());
            helper.runAfterDelay(STEP, () -> {
                int fedDown = down.storedEnergy();
                int fedEast = east.storedEnergy();
                int left = battery.storedEnergy();
                level.setBlock(SHORT_BATTERY.below(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(SHORT_BATTERY.east(), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(SHORT_BATTERY, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(fedDown == held, "the pad below a battery holding " + held + " FE (rate " + rate + ") got " + fedDown + " FE, not all of it");
                helper.assertTrue(fedEast == 0, "the pad east of the battery was fed " + fedEast + " FE before the pad below had all it held: the side order changed");
                helper.assertTrue(left == 0, "the battery kept " + left + " FE of " + held);
                helper.succeed();
            });
        });
    }

    /**
     * A full Hull Battery walled in stone hands nothing on and never builds a cache: a side with no block entity is looked up straight,
     * as a Solar Panel's and a Wired Plate's are (only a block entity's lookup is dear enough to cache, {@link NeighbourEnergy#get}).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHullBatteryWalledInStoneLooksItsSidesUpStraight(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, BARE_BATTERY, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            HullBatteryBlockEntity battery = place(level, BARE_BATTERY, ModBlocks.HULL_BATTERY.get(), HullBatteryBlockEntity.class);
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                level.setBlock(BARE_BATTERY.relative(side), Blocks.STONE.defaultBlockState(), 3);
            }
            battery.changeStored(battery.energyCapacity());
            helper.runAfterDelay(STEP, () -> {
                int held = battery.storedEnergy();
                boolean built = battery.neighbourEnergy().built();
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                    level.setBlock(BARE_BATTERY.relative(side), Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(BARE_BATTERY, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(held == battery.energyCapacity(), "a full battery walled in stone handed power on: it holds " + held + " FE");
                helper.assertTrue(!built, "a battery walled in stone put its stone sides through the cache");
                helper.succeed();
            });
        });
    }

    /**
     * A panel walled in stone in the dark, down to its last 1 FE, shares with no panel but still hands that 1 FE on: its stone sides are
     * bare and looked up straight, so it never builds a cache (the review of 2026-12-01: the share loop stopped at 1 FE before it marked
     * the bare sides, and they went through the cache).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPanelDownToItsLastFeLooksUpItsPlainSidesStraight(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LAST, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarPanelBlockEntity panel = place(level, LAST, ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                level.setBlock(LAST.relative(side), Blocks.STONE.defaultBlockState(), 3);
            }
            Runnable clear = () -> {
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                    level.setBlock(LAST.relative(side), Blocks.AIR.defaultBlockState(), 3);
                }
                level.setBlock(LAST, Blocks.AIR.defaultBlockState(), 3);
            };
            SpireGameTests.until(helper, 200, () -> {
                panel.refresh();
                return panel.light() == 0;
            }, () -> {
                net.minecraft.nbt.CompoundTag last = new net.minecraft.nbt.CompoundTag();
                last.putInt("energy", 1);
                panel.loadCustomOnly(last, level.registryAccess());
                helper.runAfterDelay(STEP, () -> {
                    int gen = panel.generation();
                    int held = panel.storedEnergy();
                    boolean built = panel.neighbourEnergy().built();
                    clear.run();
                    helper.assertTrue(gen == 0, "a panel walled in stone makes " + gen + " FE a tick");
                    helper.assertTrue(held == 1, "a panel walled in stone holds " + held + " FE, not its last 1");
                    helper.assertTrue(!built, "a panel down to its last 1 FE put its stone sides through the cache");
                    helper.succeed();
                });
            }, () -> {
                clear.run();
                helper.fail("sky light still reaches a panel walled in stone: " + panel.light());
            });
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
        /** The most it hands a neighbour in a tick, to check a pad's gain over one tick; null where a tick's feed is not fixed. */
        private final IntSupplier perTick;
        private int phase;
        private long since;
        private long started = -1;
        private long rebuildAt;
        private ChargingPadBlockEntity first;
        private ChargingPadBlockEntity second;
        private ChargingPadBlockEntity hidden;
        private int firstWhenBroken;
        private int padBefore;

        Run(GameTestHelper helper, ServerLevel level, BlockPos source, BlockPos at, Supplier<NeighbourEnergy> cache, Runnable feed,
                IntSupplier perTick) {
            this.helper = helper;
            this.level = level;
            this.source = source;
            this.at = at;
            this.cache = cache;
            this.feed = feed;
            this.perTick = perTick;
        }

        void tick() {
            feed.run();
            long now = level.getGameTime();
            boolean stepDone = now - since >= STEP;
            switch (phase) {
                case 0 -> {
                    // Wait until it has looked at its sides (a barrel to the east, a block entity with no energy) and its next rebuild is far
                    // enough off.
                    NeighbourEnergy neighbours = cache.get();
                    if (started < 0) {
                        started = now;
                    }
                    helper.assertTrue(neighbours.built() || now - started < 2 * STEP,
                            "it has not asked its cache for a side in " + (now - started) + " ticks: no cache is in use");
                    if (neighbours.built() && neighbours.rebuildAt() - now >= WINDOW) {
                        rebuildAt = neighbours.rebuildAt();
                        first = place(level, at, ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
                        next(now);
                    }
                }
                case 1 -> {
                    oneTick(first, now);
                    if (stepDone) {
                        helper.assertTrue(first.storedEnergy() > 0,
                                "a pad put down beside it in a barrel's place got nothing: the cache kept the barrel's answer");
                        firstWhenBroken = first.storedEnergy();
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(at, Blocks.BARREL.defaultBlockState(), 3);
                        next(now);
                    }
                }
                case 2 -> {
                    if (stepDone) {
                        helper.assertTrue(first.storedEnergy() == firstWhenBroken, "a pad broken for a barrel was still fed: it held " + firstWhenBroken
                                + " FE when broken and " + first.storedEnergy() + " now");
                        second = place(level, at, ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
                        next(now);
                    }
                }
                case 3 -> {
                    oneTick(second, now);
                    if (stepDone) {
                        helper.assertTrue(second.storedEnergy() > 0, "a pad put back in the barrel's place got nothing");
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

        /**
         * The second and third ticks after a pad goes down: what it gained between them is exactly one tick's offer, the rate or the pad's
         * room if less (the review of 2026-12-02: a pad offered twice in a tick, or offered all the source holds, gains more and fails here).
         */
        private void oneTick(ChargingPadBlockEntity pad, long now) {
            if (perTick == null) {
                return;
            }
            if (now - since == 1) {
                padBefore = pad.storedEnergy();
            } else if (now - since == 2) {
                int expected = Math.min(perTick.getAsInt(), pad.energyCapacity() - padBefore);
                int gained = pad.storedEnergy() - padBefore;
                helper.assertTrue(expected > 0, "the pad was full (" + padBefore + " FE) a tick after it went down: it took more than one tick's offer"
                        + " at once, or the rate is not below a pad's capacity and its gain proves nothing");
                helper.assertTrue(gained == expected, "a pad beside it gained " + gained + " FE in one tick, not " + expected
                        + " (the rate or its room): it was offered other than one tick's worth");
            }
        }

        private void next(long now) {
            phase++;
            since = now;
        }
    }
}
