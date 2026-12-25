package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.AlarmPanelBlock;
import com.voidreclaimer.hull.AlarmPanelBlockEntity;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.LightPower;
import com.voidreclaimer.hull.ShipLightBlock;
import com.voidreclaimer.hull.ShipLightBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Alarm Light and the Alarm Panel: what sets a vessel's alarm off, and what ends it. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class AlarmGameTests {
    /** Ticks in which every light and panel has looked again. */
    private static final int LOOK = LightPower.STEP + AlarmPanelBlockEntity.EVERY + 2;

    private AlarmGameTests() {}

    private record Do(int after, Runnable what) {}

    private static void run(GameTestHelper helper, Iterator<Do> steps) {
        if (steps.hasNext()) {
            Do step = steps.next();
            helper.runAfterDelay(step.after(), () -> {
                step.what().run();
                run(helper, steps);
            });
        } else {
            helper.succeed();
        }
    }

    private static void power(ServerLevel level, BlockPos light) {
        ((ShipLightBlockEntity) level.getBlockEntity(light)).energy().receiveEnergy(2000, false);
    }

    private static boolean lit(ServerLevel level, BlockPos light) {
        return level.getBlockState(light).getValue(ShipLightBlock.LIT);
    }

    private static AlarmPanelBlockEntity panel(ServerLevel level, BlockPos at) {
        return (AlarmPanelBlockEntity) level.getBlockEntity(at);
    }

    /**
     * Aboard, one panel sets off every light with power and shows on the other panel, which silences it for good. Damage sets it off too, weather's wear
     * does not, and a hand silences that as well.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aVesselsAlarmSoundsForAPanelAndForDamage(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(1_741_000, 200, 0);
        String name = "Alarm " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            BlockState below = ModBlocks.ALARM_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.DOWN);
            var result = StationRigs.anchorStation(server, level, anchor, name, 8, (space, deck) -> {
                // The panels hang under the deck, so their signals reach no light on it.
                for (int z : new int[] {0, 3, 6}) {
                    space.setBlock(deck.south(z).above(), ModBlocks.ALARM_LIGHT.get().defaultBlockState(), 3);
                }
                space.setBlock(deck.south(1).below(), below, 3);
                space.setBlock(deck.south(5).below(), below, 3);
                space.setBlock(deck.south(7).above(), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
            });
            helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            BlockPos[] at = new BlockPos[1];
            PlotTicks.whenAboardTicks(helper, () -> {
                var aboard = StationRigs.anchorOf(level, name);
                at[0] = aboard == null ? null : aboard.getBlockPos().south();
                return at[0] == null ? null : com.voidreclaimer.ship.Ships.shipAt(level, at[0]);
            }, 2, () -> {
                BlockPos deck = at[0];
                BlockPos near = deck.above();
                BlockPos far = deck.south(3).above();
                BlockPos unpowered = deck.south(6).above();
                BlockPos first = deck.south(1).below();
                BlockPos second = deck.south(5).below();
                BlockPos hull = deck.south(7).above();
                power(level, near);
                power(level, far);
                run(helper, List.of(
                        new Do(LOOK, () -> helper.assertTrue(!lit(level, near) && !lit(level, far) && !panel(level, first).isSounding(), "with no alarm a light shines, or a panel sounds")),
                        new Do(1, () -> panel(level, first).press()),
                        // Longer than one call lasts: the panel keeps calling.
                        new Do(60, () -> {
                            helper.assertTrue(lit(level, near) && lit(level, far) && !lit(level, unpowered), "called: near " + lit(level, near) + ", far " + lit(level, far)
                                    + ", without power " + lit(level, unpowered));
                            helper.assertTrue(!level.getBlockState(near).getValue(ShipLightBlock.POWERED), "a panel's signal reached the light, so this proves nothing");
                            helper.assertTrue(level.getBlockState(second).getValue(AlarmPanelBlock.SOUNDING) && "called".equals(panel(level, second).reason()),
                                    "the other panel shows " + panel(level, second).reason());
                            panel(level, second).press();
                        }),
                        new Do(60, () -> {
                            helper.assertTrue(!lit(level, near) && !lit(level, far) && !level.getBlockState(first).getValue(AlarmPanelBlock.SOUNDING),
                                    "silenced at the other panel it still sounds");
                            helper.assertTrue(BlockWearStage.wear(level, hull, 1, BlockWearStage.WEATHER) == BlockWearStage.WORN, "weather wore nothing");
                        }),
                        new Do(LOOK, () -> {
                            helper.assertTrue(!lit(level, near), "weather's wear set it off");
                            BlockWearStage.wear(level, hull, 1, BlockWearStage.CRASH);
                        }),
                        new Do(LOOK, () -> {
                            helper.assertTrue(lit(level, near) && lit(level, far) && "damage".equals(panel(level, first).reason()), "damaged: near " + lit(level, near) + ", far "
                                    + lit(level, far) + ", because of " + panel(level, first).reason());
                            panel(level, first).press();
                        }),
                        new Do(LOOK, () -> {
                            boolean quiet = !lit(level, near) && !panel(level, first).isSounding();
                            StationRigs.remove(server, level, anchor, name);
                            helper.assertTrue(quiet, "a hand didn't silence a damage alarm");
                        })).iterator());
            });
        });
    }

    /** Off a vessel a light answers to a signal, and a panel is a lever: through the block it is on, and no longer once broken. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void offAVesselAnAlarmLightAnswersToASignal(GameTestHelper helper) {
        BlockPos block = new BlockPos(1_742_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, block, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos light = block.above();
            BlockPos panel = block.below();
            level.setBlock(block, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(light, ModBlocks.ALARM_LIGHT.get().defaultBlockState(), 3);
            level.setBlock(panel, ModBlocks.ALARM_PANEL.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.DOWN), 3);
            power(level, light);
            run(helper, List.of(
                    new Do(LOOK, () -> {
                        helper.assertTrue(!lit(level, light), "with power and no signal it shines");
                        panel(level, panel).press();
                    }),
                    new Do(LOOK, () -> {
                        helper.assertTrue(lit(level, light), "a panel through the block doesn't light it");
                        panel(level, panel).press();
                    }),
                    new Do(LOOK, () -> {
                        helper.assertTrue(!lit(level, light), "pressed again, the panel still lights it");
                        panel(level, panel).press();
                    }),
                    new Do(LOOK, () -> {
                        helper.assertTrue(lit(level, light), "pressed a third time, it doesn't light it");
                        level.setBlock(panel, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }),
                    new Do(LOOK, () -> {
                        boolean dark = !lit(level, light);
                        level.removeBlock(light, false);
                        level.removeBlock(block, false);
                        helper.assertTrue(dark, "with its panel broken the light still shines");
                    })).iterator());
        });
    }
}
