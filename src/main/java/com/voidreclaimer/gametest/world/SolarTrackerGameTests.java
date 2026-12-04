package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.machine.SolarOutput;
import com.voidreclaimer.machine.SolarTrackerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Solar Tracker: sunlight turns it, darkness stops it, and its output follows the light. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SolarTrackerGameTests {
    private SolarTrackerGameTests() {}

    private static final BlockPos AREA = new BlockPos(324_008, 80, 8);

    private static float stress(SolarTrackerBlockEntity tracker) {
        return tracker.calculateAddedStressCapacity() * tracker.getGeneratedSpeed();
    }

    /** Deep space's sun turns it at its speed with the light's share of its stress; a sealed box around it stops it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void sunlightTurnsATrackerAndDarknessStopsIt(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(AREA, ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), 3);
            SolarTrackerBlockEntity tracker = (SolarTrackerBlockEntity) level.getBlockEntity(AREA);
            tracker.refresh();
            helper.assertTrue(tracker.light() > 0, "no sky light reaches an open tracker in deep space");
            helper.assertTrue(tracker.getGeneratedSpeed() == Config.SOLAR_TRACKER_RPM.get(), "speed in sunlight " + tracker.getGeneratedSpeed());
            helper.assertTrue(tracker.getSpeed() == Config.SOLAR_TRACKER_RPM.get(), "the network does not turn in sunlight: " + tracker.getSpeed());
            float sunny = stress(tracker);
            float wanted = (float) (SolarOutput.share(tracker.light()) * Config.SOLAR_TRACKER_STRESS.get());
            helper.assertTrue(sunny > 0 && Math.abs(sunny - wanted) < 0.01f, "stress in sunlight " + sunny + ", wanted " + wanted);

            var toggle = Config.TOGGLES.get("solarTracker");
            try {
                toggle.set(false);
                helper.assertTrue(tracker.getGeneratedSpeed() == 0f, "turned while switched off");
            } finally {
                toggle.set(true);
            }

            // A hollow stone box, the tracker and the block above it inside: no sky light gets in once the light engine catches up.
            BlockPos.betweenClosed(AREA.offset(-2, -2, -2), AREA.offset(2, 3, 2)).forEach(p -> {
                boolean shell = Math.abs(p.getX() - AREA.getX()) == 2 || Math.abs(p.getZ() - AREA.getZ()) == 2
                        || p.getY() == AREA.getY() - 2 || p.getY() == AREA.getY() + 3;
                if (shell) {
                    level.setBlock(p.immutable(), Blocks.STONE.defaultBlockState(), 3);
                }
            });
            SpireGameTests.until(helper, 200, () -> {
                tracker.refresh();
                return tracker.light() == 0;
            }, () -> {
                helper.assertTrue(tracker.getGeneratedSpeed() == 0f, "turned in the dark: " + tracker.getGeneratedSpeed());
                helper.assertTrue(tracker.getSpeed() == 0f, "the network still turns in the dark: " + tracker.getSpeed());
                helper.assertTrue(stress(tracker) == 0f, "gave stress in the dark: " + stress(tracker));
                BlockPos.betweenClosed(AREA.offset(-2, -2, -2), AREA.offset(2, 3, 2)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
                helper.succeed();
            }, () -> {
                BlockPos.betweenClosed(AREA.offset(-2, -2, -2), AREA.offset(2, 3, 2)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
                helper.fail("sky light still reaches a tracker sealed in stone: " + tracker.light());
            });
        });
    }

    private static final BlockPos SHADE = new BlockPos(324_108, 80, 8);

    private static boolean saysShaded(SolarTrackerBlockEntity tracker) {
        java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        tracker.addMachineLines(lines);
        return lines.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                && words.getKey().equals("goggles.void_reclaimer.shaded"));
    }

    private static int sky(ServerLevel level) {
        return level.getBrightness(net.minecraft.world.level.LightLayer.SKY, SHADE.above());
    }

    private static void clearShade(ServerLevel level) {
        BlockPos.betweenClosed(SHADE.offset(-3, 1, -3), SHADE.offset(3, 13, 3)).forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
    }

    /**
     * Row n1126f-shaded-tracker-says-nothing (replay finding 74, the owner's answer of 2026-11-26): a block within the eight blocks above
     * a tracker takes a tenth of its light and its goggles say "Shaded"; a lone block higher up, which the game's light counts just the
     * same, costs nothing and says nothing; a wide roof at that height still shades it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void onlyABlockCloseAboveOrAWideRoofShadesATracker(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, SHADE, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clearShade(level);
            level.setBlock(SHADE, ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), 3);
            SolarTrackerBlockEntity tracker = (SolarTrackerBlockEntity) level.getBlockEntity(SHADE);
            Runnable tidy = () -> {
                clearShade(level);
                level.setBlock(SHADE, Blocks.AIR.defaultBlockState(), 3);
            };
            int reach = Config.SUN_SHADE_REACH.get();
            BlockPos near = SHADE.above(reach);
            BlockPos far = SHADE.above(reach + 4);
            SpireGameTests.until(helper, 100, () -> sky(level) == 15, () -> {
                tracker.refresh();
                int open = tracker.light();
                helper.assertTrue(open == SolarOutput.FULL_SKY_LIGHT && !saysShaded(tracker), "an open tracker reads " + open + ", shaded " + saysShaded(tracker));
                level.setBlock(near, Blocks.STONE.defaultBlockState(), 3);
                SpireGameTests.until(helper, 100, () -> sky(level) == 14, () -> {
                    tracker.refresh();
                    helper.assertTrue(tracker.light() == open - 1, "a block " + reach + " above left the light at " + tracker.light());
                    helper.assertTrue(saysShaded(tracker), "a tracker under a block close above does not say Shaded");
                    level.setBlock(far, Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(20, () -> {
                        tracker.refresh();
                        helper.assertTrue(sky(level) == 14, "the game's light under a lone block far above is " + sky(level) + ": the test proves nothing");
                        helper.assertTrue(tracker.light() == open, "a lone block " + (reach + 4) + " above left the light at " + tracker.light());
                        helper.assertTrue(!saysShaded(tracker), "a tracker under a lone block far above says Shaded");
                        float wanted = (float) (double) Config.SOLAR_TRACKER_STRESS.get();
                        helper.assertTrue(Math.abs(stress(tracker) - wanted) < 0.01f, "stress under a lone block far above " + stress(tracker));
                        BlockPos.betweenClosed(far.offset(-3, 0, -3), far.offset(3, 0, 3)).forEach(p -> level.setBlock(p.immutable(), Blocks.STONE.defaultBlockState(), 3));
                        SpireGameTests.until(helper, 200, () -> sky(level) <= 13, () -> {
                            tracker.refresh();
                            helper.assertTrue(tracker.light() == open - (14 - sky(level)) && tracker.light() < open,
                                    "a wide roof far above (the game's light " + sky(level) + ") left the light at " + tracker.light());
                            helper.assertTrue(saysShaded(tracker), "a tracker under a wide roof does not say Shaded");
                            tidy.run();
                            helper.succeed();
                        }, tidy);
                    });
                }, tidy);
            }, tidy);
        });
    }

    private static final BlockPos BODY_SHADE = new BlockPos(324_208, 80, 8);

    /**
     * Row n1127d-body-charging-shade (the owner's answer of 2026-11-27): what a body and a Helper Drone charge by follows the same shade
     * rule as the trackers. A block within the eight blocks above takes a fifteenth of the sunlight; a lone block higher up, which the
     * game's light counts just the same, takes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBodysSunlightFollowsTheShadeRule(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, BODY_SHADE, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Runnable tidy = () -> BlockPos.betweenClosed(BODY_SHADE.offset(-3, -1, -3), BODY_SHADE.offset(3, 13, 3))
                    .forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
            tidy.run();
            net.minecraft.world.entity.Entity looker = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(level);
            net.minecraft.world.phys.Vec3 eyes = net.minecraft.world.phys.Vec3.atCenterOf(BODY_SHADE);
            java.util.function.IntSupplier sky = () -> level.getBrightness(net.minecraft.world.level.LightLayer.SKY, BODY_SHADE);
            java.util.function.IntSupplier fifteenths = () -> Math.round(com.voidreclaimer.energy.EnergyTicker.sunExposure(looker, eyes) * 15f);
            int reach = Config.SUN_SHADE_REACH.get();
            BlockPos near = BODY_SHADE.above(reach);
            BlockPos far = BODY_SHADE.above(reach + 4);
            SpireGameTests.until(helper, 100, () -> sky.getAsInt() == 15, () -> {
                int open = fifteenths.getAsInt();
                helper.assertTrue(open > 1, "the open sun gives a body " + open + " fifteenths");
                level.setBlock(near, Blocks.STONE.defaultBlockState(), 3);
                SpireGameTests.until(helper, 100, () -> sky.getAsInt() == 14, () -> {
                    int close = fifteenths.getAsInt();
                    helper.assertTrue(close == open - 1, "a block " + reach + " above left a body's sunlight at " + close + " of " + open);
                    level.setBlock(far, Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(20, () -> {
                        int light = sky.getAsInt();
                        int lone = fifteenths.getAsInt();
                        tidy.run();
                        helper.assertTrue(light == 14, "the game's light under a lone block far above is " + light + ": the test proves nothing");
                        helper.assertTrue(lone == open, "a lone block " + (reach + 4) + " above left a body's sunlight at " + lone + " of " + open);
                        helper.succeed();
                    });
                }, tidy);
            }, tidy);
        });
    }

    /** The Mk II follows the same light with its own numbers: 32 RPM and up to 2,048 SU in deep space's sun. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMk2TrackerTurnsFasterWithMoreStress(GameTestHelper helper) {
        BlockPos pos = AREA.east(1_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.SOLAR_TRACKER_MK2.get().defaultBlockState(), 3);
            SolarTrackerBlockEntity tracker = (SolarTrackerBlockEntity) level.getBlockEntity(pos);
            tracker.refresh();
            helper.assertTrue(tracker.light() > 0, "no sky light reaches an open Mk II in deep space");
            helper.assertTrue(tracker.getSpeed() == Config.SOLAR_TRACKER_MK2_RPM.get(), "the network turns at " + tracker.getSpeed());
            float stress = stress(tracker);
            float wanted = (float) (SolarOutput.share(tracker.light()) * Config.SOLAR_TRACKER_MK2_STRESS.get());
            helper.assertTrue(Math.abs(stress - wanted) < 0.01f, "Mk II stress " + stress + ", wanted " + wanted);
            helper.assertTrue(wanted > Config.SOLAR_TRACKER_STRESS.get(), "a Mk II gives no more than a first tracker");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }
    private static final BlockPos RESTART_SPOT = AREA.east(2_000);

    /** What the tracker's network can carry, as Create counts it: every loaded source and what it remembers of the ones not loaded. */
    private static float capacity(SolarTrackerBlockEntity tracker) {
        return tracker.getOrCreateNetwork().calculateCapacity();
    }

    /**
     * A tracker turning a shaft, and the server stops and saves. Its network is saved with the tracker's capacity in it, which
     * {@link #aTrackerGivesNoMoreStressAfterARestartAfterRestart} must find again and no more: a tracker that read as stopped while it
     * loaded left its saved capacity in the network and added its own again, 256 SU more at every load (seen in a client, 2026-11-23).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTrackerGivesNoMoreStressAfterARestartBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(RESTART_SPOT, ModBlocks.SOLAR_TRACKER.get().defaultBlockState(), 3);
            SolarTrackerBlockEntity tracker = (SolarTrackerBlockEntity) level.getBlockEntity(RESTART_SPOT);
            float wanted = Config.SOLAR_TRACKER_STRESS.get().floatValue();
            SpireGameTests.until(helper, 100, () -> tracker.getSpeed() == Config.SOLAR_TRACKER_RPM.get() && Math.abs(capacity(tracker) - wanted) < 0.01f,
                    () -> helper.runAfterDelay(10, helper::succeed),
                    () -> helper.fail("a new tracker's network carries " + capacity(tracker) + " SU at speed " + tracker.getSpeed() + ", wanted " + wanted));
        });
    }

    /**
     * After the restart the tracker turns again and its network carries one tracker's stress, as before the stop. The area is not
     * cleared here ({@code inLoadedArea} would take the tracker away): the chunk is forced and the tracker waited for.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTrackerGivesNoMoreStressAfterARestartAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, true);
        float wanted = Config.SOLAR_TRACKER_STRESS.get().floatValue();
        // Twenty ticks on from its first turn: the old fault added the second share a tick after the load.
        int[] turning = {0};
        helper.runAfterDelay(5, () -> SpireGameTests.until(helper, 300,
                () -> level.getBlockEntity(RESTART_SPOT) instanceof SolarTrackerBlockEntity tracker && tracker.light() > 0
                        && tracker.getSpeed() == Config.SOLAR_TRACKER_RPM.get() && ++turning[0] > 20,
                () -> {
                    float carries = capacity((SolarTrackerBlockEntity) level.getBlockEntity(RESTART_SPOT));
                    level.setBlock(RESTART_SPOT, Blocks.AIR.defaultBlockState(), 3);
                    helper.assertTrue(Math.abs(carries - wanted) < 0.01f, "after a restart the tracker's network carries " + carries + " SU, wanted " + wanted);
                    helper.succeed();
                },
                () -> helper.fail("no tracker turned after the restart: " + level.getBlockState(RESTART_SPOT))));
    }
}
