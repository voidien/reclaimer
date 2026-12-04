package com.voidreclaimer.gametest.control;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.create.HoloDisplaySetup;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 18: the Device readout, a Create Display Link source for our blocks that store energy or fluid. The Display Link reads the
 * block behind it and writes the lines to a Holo Projector (a target of ours), the way a player's board would show them.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DisplaySourceGameTests {
    private static final ResourceLocation STORM = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");

    private DisplaySourceGameTests() {}

    /** A Display Link above {@code source} that writes to {@code projector}, offering what Create offers for that block. */
    private static DisplayLinkBlockEntity linkAbove(ServerLevel level, BlockPos source, BlockPos projector) {
        BlockPos link = source.above();
        level.setBlock(link, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, Direction.UP), 3);
        DisplayLinkBlockEntity display = (DisplayLinkBlockEntity) level.getBlockEntity(link);
        display.target(projector);
        display.targetLine = 0;
        return display;
    }

    /**
     * A Heater (a Forge Energy buffer) offers the Device readout to a Display Link, and what the link sends is the block's name and its
     * energy; an Electrolyzer (tanks only) offers it too, and sends its tank; a Sky Sensor (neither) does not offer it, so Create drops it
     * from a link and sends nothing, and asked directly the source says there is no reading.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDeviceReadoutGoesToADisplayLink(GameTestHelper helper) {
        BlockPos heater = new BlockPos(522_000, 80, 0);
        TestAreas.inLoadedArea(helper, heater, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos projectorAt = heater.east(3);
            HoloProjectorBlockEntity projector = HoloGameTests.place(level, projectorAt);

            level.setBlock(heater, ModBlocks.HEATER.get().defaultBlockState(), 3);
            level.getCapability(Capabilities.EnergyStorage.BLOCK, heater, null).receiveEnergy(1234, false);
            helper.assertTrue(DisplaySource.getAll(level, heater).contains(HoloDisplaySetup.DEVICE.get()),
                    "a Heater does not offer the Device readout to a Display Link: " + DisplaySource.getAll(level, heater));
            DisplayLinkBlockEntity link = linkAbove(level, heater, projectorAt);
            link.activeSource = HoloDisplaySetup.DEVICE.get();
            link.updateGatheredData();
            helper.assertTrue(projector.display().text(0).equals(ModBlocks.HEATER.get().getName().getString()), "name line: " + projector.display().texts());
            helper.assertTrue(projector.display().text(1).startsWith("Energy 1234 / "), "energy line: " + projector.display().texts());

            BlockPos electrolyzer = heater.south(6);
            level.setBlock(electrolyzer, ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            helper.assertTrue(DisplaySource.getAll(level, electrolyzer).contains(HoloDisplaySetup.DEVICE.get()),
                    "an Electrolyzer does not offer the Device readout: " + DisplaySource.getAll(level, electrolyzer));
            DisplayLinkBlockEntity tank = linkAbove(level, electrolyzer, projectorAt);
            tank.activeSource = HoloDisplaySetup.DEVICE.get();
            tank.updateGatheredData();
            helper.assertTrue(projector.display().text(0).equals(ModBlocks.ELECTROLYZER.get().getName().getString()), "name line: " + projector.display().texts());
            helper.assertTrue(projector.display().text(1).endsWith(" mB"), "tank line: " + projector.display().texts());

            BlockPos sensor = heater.south(12);
            level.setBlock(sensor, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
            helper.assertTrue(!DisplaySource.getAll(level, sensor).contains(HoloDisplaySetup.DEVICE.get()),
                    "a Sky Sensor offers the Device readout: " + DisplaySource.getAll(level, sensor));
            DisplayLinkBlockEntity none = linkAbove(level, sensor, projectorAt);
            none.activeSource = HoloDisplaySetup.DEVICE.get();
            none.updateGatheredData();
            // Create drops a source the block does not offer, and sends nothing: the board still shows the Electrolyzer.
            helper.assertTrue(none.activeSource == null && projector.display().text(0).equals(ModBlocks.ELECTROLYZER.get().getName().getString()),
                    "a source the block does not offer was sent: " + projector.display().texts());
            // A block a pack put in the tag that stores nothing reads "No reading" (asked for directly: Create would not offer it here).
            var reading = HoloDisplaySetup.DEVICE.get().provideText(new DisplayLinkContext(level, none), null);
            helper.assertTrue(reading.size() == 1 && reading.get(0).getContents() instanceof TranslatableContents key
                    && key.getKey().equals("void_reclaimer.display_source.device.none"), "no reading: " + reading);
            helper.assertTrue(HoloDisplaySetup.DEVICE.get().getPassiveRefreshTicks() == 20, "the readout does not refresh once a second");
            helper.succeed();
        });
    }

    /**
     * A Sky Sensor offers the Sky readout to a Display Link (and not the Device readout), and what the link sends follows the sky: the cloud
     * line, the weather line through calm, the warning and the storm itself, and the Dyson tier and shell lines as the sphere grows.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "display_sky")
    public static void aSkyReadoutGoesToADisplayLink(GameTestHelper helper) {
        BlockPos sensor = new BlockPos(522_200, 80, 0);
        TestAreas.inLoadedArea(helper, sensor, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DysonSphereData savedSphere = DysonSphereData.of(level);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            try {
                BlockPos projectorAt = sensor.east(3);
                HoloProjectorBlockEntity projector = HoloGameTests.place(level, projectorAt);
                level.setBlock(sensor, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
                helper.assertTrue(DisplaySource.getAll(level, sensor).contains(HoloDisplaySetup.SKY.get()),
                        "a Sky Sensor does not offer the Sky readout to a Display Link: " + DisplaySource.getAll(level, sensor));
                DisplayLinkBlockEntity link = linkAbove(level, sensor, projectorAt);
                link.activeSource = HoloDisplaySetup.SKY.get();
                link.updateGatheredData();
                helper.assertTrue(projector.display().text(0).equals("Clear space") || projector.display().text(0).startsWith("Cloud "),
                        "cloud line: " + projector.display().texts());
                helper.assertTrue(projector.display().text(1).equals("Weather calm"), "calm line: " + projector.display().texts());

                helper.assertTrue(SpaceWeatherTicker.start(level, STORM), "no such weather");
                link.updateGatheredData();
                helper.assertTrue(projector.display().text(1).equals("Weather test_storm in 2 s"), "warning line: " + projector.display().texts());
                SpaceWeatherTicker.second(level);
                SpaceWeatherTicker.second(level);
                link.updateGatheredData();
                helper.assertTrue(projector.display().text(1).startsWith("Weather test_storm ") && projector.display().text(1).endsWith(" s left"),
                        "storm line: " + projector.display().texts());

                Dyson.set(level.getServer(), savedSphere.withSatellites(123).withTrusses(4));
                link.updateGatheredData();
                helper.assertTrue(projector.display().text(2).equals("Dyson tier 2"), "tier line: " + projector.display().texts());
                helper.assertTrue(projector.display().text(3).equals("Dyson shell 0%"), "an unbuilt shell line: " + projector.display().texts());
                // The thresholds are the config's (Dyson.set refreshes them): three quarters of the shell's total is past the lattice and short of the end.
                Dyson.set(level.getServer(), savedSphere.withSatellites(123).withTrusses(Config.DYSON_SHELL_TOTAL.get() * 3 / 4));
                link.updateGatheredData();
                helper.assertTrue(projector.display().text(2).equals("Dyson tier 3") && projector.display().text(3).equals("Dyson shell 75%"),
                        "a shell three quarters built: " + projector.display().texts());
                helper.assertTrue(HoloDisplaySetup.SKY.get().getPassiveRefreshTicks() == 20, "the readout does not refresh once a second");
            } finally {
                SpaceWeatherTicker.stop(level);
                Dyson.set(level.getServer(), savedSphere);
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                level.setBlock(sensor, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /** Sets {@code at} to {@code block}, links a Display Link above it to the projector and sends the Machine readout once. */
    private static void sendMachine(ServerLevel level, GameTestHelper helper, BlockPos at, Block block, BlockPos projectorAt) {
        level.setBlock(at, block.defaultBlockState(), 3);
        helper.assertTrue(DisplaySource.getAll(level, at).contains(HoloDisplaySetup.MACHINE.get()),
                block.getName().getString() + " does not offer the Machine readout to a Display Link: " + DisplaySource.getAll(level, at));
        DisplayLinkBlockEntity link = linkAbove(level, at, projectorAt);
        link.activeSource = HoloDisplaySetup.MACHINE.get();
        link.updateGatheredData();
    }

    /**
     * The Machine readout (the Helm's state, a machine's progress): a Helm, a Chemical Thruster, a Spinner and an Electrolyzer offer it to a
     * Display Link, and what the link sends is that machine's own Holo readout (the first line names it); the Electrolyzer offers the Device
     * readout beside it, since a block can offer several. A Heater (in the device tag only) and a Sky Sensor do not offer it, and a block of the
     * tag that no readout reads (a pack's) says "No reading".
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "display_machine")
    public static void aMachineReadoutGoesToADisplayLink(GameTestHelper helper) {
        BlockPos helm = new BlockPos(522_400, 80, 0);
        TestAreas.inLoadedArea(helper, helm, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos projectorAt = helm.east(3);
            HoloProjectorBlockEntity projector = HoloGameTests.place(level, projectorAt);

            sendMachine(level, helper, helm, ModBlocks.HELM.get(), projectorAt);
            helper.assertTrue(projector.display().text(0).equals("HELM") && projector.display().text(1).equals("Not aboard a ship"),
                    "the Helm's lines: " + projector.display().texts());

            sendMachine(level, helper, helm.south(6), ModBlocks.CHEMICAL_THRUSTER.get(), projectorAt);
            helper.assertTrue(projector.display().text(0).equals("THRUSTER") && projector.display().text(1).startsWith("Throttle ")
                    && projector.display().text(3).startsWith("Fuel "), "the thruster's lines: " + projector.display().texts());

            sendMachine(level, helper, helm.south(12), ModBlocks.SPINNER.get(), projectorAt);
            helper.assertTrue(projector.display().text(0).equals("SPINNER") && projector.display().text(1).startsWith("Cycle "),
                    "the Spinner's lines: " + projector.display().texts());

            BlockPos electrolyzer = helm.south(18);
            sendMachine(level, helper, electrolyzer, ModBlocks.ELECTROLYZER.get(), projectorAt);
            helper.assertTrue(projector.display().text(0).equals("ELECTROLYZER") && projector.display().text(1).startsWith("Cycle "),
                    "the Electrolyzer's lines: " + projector.display().texts());
            helper.assertTrue(DisplaySource.getAll(level, electrolyzer).contains(HoloDisplaySetup.DEVICE.get()),
                    "the Electrolyzer lost the Device readout: " + DisplaySource.getAll(level, electrolyzer));

            BlockPos heater = helm.south(24);
            level.setBlock(heater, ModBlocks.HEATER.get().defaultBlockState(), 3);
            helper.assertTrue(!DisplaySource.getAll(level, heater).contains(HoloDisplaySetup.MACHINE.get()),
                    "a Heater offers the Machine readout: " + DisplaySource.getAll(level, heater));
            BlockPos sensor = helm.south(30);
            level.setBlock(sensor, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
            helper.assertTrue(!DisplaySource.getAll(level, sensor).contains(HoloDisplaySetup.MACHINE.get()),
                    "a Sky Sensor offers the Machine readout: " + DisplaySource.getAll(level, sensor));
            // Asked for directly (a pack put the block in the tag): no machine readout reads a Sky Sensor.
            DisplayLinkBlockEntity none = linkAbove(level, sensor, projectorAt);
            var reading = HoloDisplaySetup.MACHINE.get().provideText(new DisplayLinkContext(level, none), null);
            helper.assertTrue(reading.size() == 1 && reading.get(0).getContents() instanceof TranslatableContents key
                    && key.getKey().equals("void_reclaimer.display_source.machine.none"), "no reading: " + reading);
            helper.assertTrue(HoloDisplaySetup.MACHINE.get().getPassiveRefreshTicks() == 20, "the readout does not refresh once a second");
            helper.succeed();
        });
    }
}
