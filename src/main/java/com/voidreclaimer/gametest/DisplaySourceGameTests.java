package com.voidreclaimer.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.create.HoloDisplaySetup;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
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
        NaniteGameTests.inLoadedArea(helper, heater, 4, () -> {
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
}
