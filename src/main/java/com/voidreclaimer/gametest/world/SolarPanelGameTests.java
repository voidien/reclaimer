package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.machine.SolarPanelBlockEntity;
import com.voidreclaimer.machine.SolarPanelRules;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Solar Panel: sunlight fills it, it feeds what it touches but not another panel, and darkness stops it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SolarPanelGameTests {
    private SolarPanelGameTests() {}

    private static final BlockPos AREA = new BlockPos(327_002, 80, 8);
    private static final int WAIT = 40;

    private static <T> T place(ServerLevel level, BlockPos pos, Block block, Class<T> type) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        return type.cast(level.getBlockEntity(pos));
    }

    /** A lone panel fills; one beside a Charging Pad hands it all over; two side by side keep their own. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sunlightFillsAPanelAndItFeedsWhatItTouches(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AREA.east(5), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarPanelBlockEntity lone = place(level, AREA, ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            SolarPanelBlockEntity feeder = place(level, AREA.east(4), ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            ChargingPadBlockEntity pad = place(level, AREA.east(5), ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
            SolarPanelBlockEntity left = place(level, AREA.east(8), ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            SolarPanelBlockEntity right = place(level, AREA.east(9), ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            helper.assertTrue(lone.energy().receiveEnergy(100, false) == 0, "a panel took energy in");
            helper.runAfterDelay(WAIT, () -> {
                int gen = lone.generation();
                helper.assertTrue(lone.light() > 0 && gen == SolarPanelRules.gain(lone.light(), Config.SOLAR_PANEL_FE_PER_TICK.get()) && gen > 0,
                        "an open panel makes " + gen + " FE a tick at light " + lone.light());
                // A client reads each later update through onDataPacket, not handleUpdateTag: a panel put down in sight showed "No
                // sunlight reaches it" with its buffer full (2026-11-21).
                SolarPanelBlockEntity client = new SolarPanelBlockEntity(AREA, level.getBlockState(AREA));
                client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(lone), level.registryAccess());
                helper.assertTrue(client.light() == lone.light() && client.generation() == gen,
                        "a client's update shows light " + client.light() + " and " + client.generation() + " FE a tick, wanted " + lone.light() + " and " + gen);
                int least = (WAIT - 10) * gen;
                helper.assertTrue(lone.storedEnergy() >= least, "a lone panel holds " + lone.storedEnergy() + ", wanted at least " + least);
                helper.assertTrue(feeder.storedEnergy() == 0, "a panel beside a pad kept " + feeder.storedEnergy());
                helper.assertTrue(pad.storedEnergy() >= least, "the pad got " + pad.storedEnergy() + ", wanted at least " + least);
                helper.assertTrue(left.storedEnergy() >= least && right.storedEnergy() >= least,
                        "two panels side by side hold " + left.storedEnergy() + " and " + right.storedEnergy());
                var toggle = Config.TOGGLES.get("solarPanel");
                toggle.set(false);
                int off = lone.generation();
                toggle.set(true);
                helper.assertTrue(off == 0, "made energy while switched off");
                for (int i : List.of(0, 4, 5, 8, 9)) {
                    level.setBlock(AREA.east(i), Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            });
        });
    }

    /**
     * Touching panels are one source: a Charging Pad at the end of a row of four gets what all four make, more than one panel
     * alone could give it, and a lone row's panels even out.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRowOfPanelsFeedsAPadAsOne(GameTestHelper helper) {
        BlockPos start = AREA.east(2_000);
        TestAreas.inLoadedArea(helper, start.east(3), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<SolarPanelBlockEntity> row = new java.util.ArrayList<>();
            for (int i = 0; i < 4; i++) {
                row.add(place(level, start.east(i), ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class));
            }
            ChargingPadBlockEntity pad = place(level, start.east(4), ModBlocks.CHARGING_PAD.get(), ChargingPadBlockEntity.class);
            helper.runAfterDelay(WAIT, () -> {
                int gen = row.get(0).generation();
                int onePanel = WAIT * gen;
                helper.assertTrue(gen > 0, "the row makes nothing");
                helper.assertTrue(pad.storedEnergy() > 2 * onePanel, "the pad got " + pad.storedEnergy() + " FE, no more than about one panel's "
                        + onePanel + ": the row does not share");
                for (int i = 0; i <= 4; i++) {
                    level.setBlock(start.east(i), Blocks.AIR.defaultBlockState(), 3);
                }
                helper.succeed();
            });
        });
    }

    /** Sealed in stone, a panel makes nothing and keeps what it had. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPanelInTheDarkMakesNothing(GameTestHelper helper) {
        BlockPos pos = AREA.east(1_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SolarPanelBlockEntity panel = place(level, pos, ModBlocks.SOLAR_PANEL.get(), SolarPanelBlockEntity.class);
            BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2)).forEach(p -> {
                boolean shell = Math.abs(p.getX() - pos.getX()) == 2 || Math.abs(p.getZ() - pos.getZ()) == 2
                        || p.getY() == pos.getY() - 2 || p.getY() == pos.getY() + 3;
                if (shell) {
                    level.setBlock(p.immutable(), Blocks.STONE.defaultBlockState(), 3);
                }
            });
            Runnable clear = () -> BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2))
                    .forEach(p -> level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), 3));
            SpireGameTests.until(helper, 200, () -> {
                panel.refresh();
                return panel.light() == 0;
            }, () -> {
                int held = panel.storedEnergy();
                helper.runAfterDelay(25, () -> {
                    int now = panel.storedEnergy();
                    clear.run();
                    helper.assertTrue(panel.generation() == 0, "made " + panel.generation() + " FE a tick in the dark");
                    helper.assertTrue(now == held, "the buffer went from " + held + " to " + now + " in the dark");
                    helper.succeed();
                });
            }, () -> {
                clear.run();
                helper.fail("sky light still reaches a panel sealed in stone: " + panel.light());
            });
        });
    }

    /**
     * Vanilla's rain and thunder run in deep space, where nothing shows them, and darken the sky the game keeps: the sun there is
     * read without them (the owner's answer n1123h-space-rain-sun), so a panel and the body's own charging get in a storm what they
     * get in clear weather. Another dimension keeps vanilla's darkening. The weather and the overworld's time are set and put back
     * within the one task, so no other test sees them.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStormInDeepSpaceDoesNotDimTheSun(GameTestHelper helper) {
        BlockPos pos = AREA.east(3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerLevel overworld = space.getServer().overworld();
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            float rain = space.getRainLevel(1.0F);
            float thunder = space.getThunderLevel(1.0F);
            float overRain = overworld.getRainLevel(1.0F);
            float overThunder = overworld.getThunderLevel(1.0F);
            long overTime = overworld.getDayTime();
            int clear;
            int clearDark;
            int clearRead;
            float clearBody;
            int storm;
            int stormDark;
            float stormBody;
            int overDark;
            int overRead;
            try {
                weather(space, 0.0F);
                clear = com.voidreclaimer.machine.Sunlight.at(space, pos);
                clearDark = space.getSkyDarken();
                clearRead = com.voidreclaimer.machine.Sunlight.skyDarken(space);
                clearBody = com.voidreclaimer.energy.EnergyTicker.sunExposure(player);
                weather(space, 1.0F);
                storm = com.voidreclaimer.machine.Sunlight.at(space, pos);
                stormDark = space.getSkyDarken();
                stormBody = com.voidreclaimer.energy.EnergyTicker.sunExposure(player);
                // Noon, so the storm is what darkens the overworld's sky: at midnight it is as dark as it gets in any weather.
                overworld.setDayTime(6_000L);
                weather(overworld, 1.0F);
                overDark = overworld.getSkyDarken();
                overRead = com.voidreclaimer.machine.Sunlight.skyDarken(overworld);
            } finally {
                space.setRainLevel(rain);
                space.setThunderLevel(thunder);
                space.updateSkyBrightness();
                overworld.setDayTime(overTime);
                overworld.setRainLevel(overRain);
                overworld.setThunderLevel(overThunder);
                overworld.updateSkyBrightness();
                TestPlayers.remove(player);
            }
            helper.assertTrue(clear > 0 && clearBody > 0f, "no sunlight at the test spot: light " + clear + ", the body's share " + clearBody);
            helper.assertTrue(clearRead == clearDark, "in clear weather deep space's sky reads darkened by " + clearRead + ", and vanilla has " + clearDark);
            helper.assertTrue(stormDark > clearDark, "the storm did not darken deep space's sky for the test: " + stormDark + " after " + clearDark);
            helper.assertTrue(storm == clear, "a storm in deep space dimmed a panel's light from " + clear + " to " + storm);
            helper.assertTrue(SolarPanelRules.gain(storm, 10) == SolarPanelRules.gain(clear, 10), "a panel makes less in the storm");
            helper.assertTrue(stormBody == clearBody, "a storm in deep space dimmed the body's sunlight from " + clearBody + " to " + stormBody);
            helper.assertTrue(overDark > 0 && overRead == overDark,
                    "the overworld's storm at noon darkens its sky by " + overDark + ", and its sunlight is read with " + overRead);
            helper.succeed();
        });
    }

    /** Sets a level's rain and thunder at once and has it work out its sky again, as its tick would. */
    private static void weather(ServerLevel level, float amount) {
        level.setRainLevel(amount);
        level.setThunderLevel(amount);
        level.updateSkyBrightness();
    }
}
