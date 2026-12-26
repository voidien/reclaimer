package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.fabricator.DustLinks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.machine.press.PoweredPressBlockEntity;
import com.voidreclaimer.machine.press.PressRules;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A Powered Press draws its Metallic dust from a Dust Tank touching it (the owner's {@code q-00kww}): what it takes, what it leaves, and nothing doubled. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PressDustTankGameTests {
    private PressDustTankGameTests() {}

    private static PoweredPressBlockEntity press(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.POWERED_PRESS.get().defaultBlockState(), 3);
        PoweredPressBlockEntity press = (PoweredPressBlockEntity) level.getBlockEntity(pos);
        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.NORTH).receiveEnergy(1_000_000, false);
        return press;
    }

    private static DustTankBlockEntity tank(ServerLevel level, BlockPos pos, Map<ResourceLocation, Float> dust) {
        level.setBlock(pos, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(pos);
        tank.dustSource().give(dust, false);
        return tank;
    }

    /** The block entity is emptied first: a broken tank would spill its dust into the next test. */
    private static void clear(ServerLevel level, BlockPos... spots) {
        for (BlockPos pos : spots) {
            if (level.getBlockEntity(pos) instanceof Clearable holder) {
                holder.clearContent();
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static void ingots(PoweredPressBlockEntity press, int count) {
        for (int pad = 0; pad < count; pad++) {
            press.items().insertItem(pad, new ItemStack(Items.IRON_INGOT), false);
        }
    }

    private static int count(PoweredPressBlockEntity press, Item item) {
        int count = 0;
        for (int slot = 0; slot < press.inventory().getSlots(); slot++) {
            ItemStack stack = press.inventory().getStackInSlot(slot);
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int sheets(PoweredPressBlockEntity press) {
        return count(press, AllItems.IRON_SHEET.get());
    }

    private static float metallic(DustData dust) {
        return dust.get(DustKinds.METALLIC);
    }

    private static String says(PoweredPressBlockEntity press) {
        List<Component> lines = new ArrayList<>();
        press.addMachineLines(lines);
        return ((TranslatableContents) lines.get(0).getContents()).getKey();
    }

    private static int stroke() {
        return Config.PRESS_TICKS.get();
    }

    /** The tank stands across a chunk's edge: the press at x 15 of its chunk. Idle or held off, the press takes nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPressBesideADustTankNeedsNoPipe(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_755_007, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            PoweredPressBlockEntity press = press(level, pos);
            DustTankBlockEntity tank = tank(level, pos.east(), Map.of(DustKinds.METALLIC, 20f));
            helper.startSequence().thenIdle(15).thenExecute(() -> {
                helper.assertTrue(metallic(tank.held()) == 20f, "with nothing to press it drew the tank down to " + metallic(tank.held()));
                press.setEnabled(false);
                ingots(press, 4);
            }).thenIdle(15).thenExecute(() -> {
                helper.assertTrue(metallic(tank.held()) == 20f, "switched off it drew the tank down to " + metallic(tank.held()));
                press.setEnabled(true);
            }).thenIdle(stroke() + 3).thenExecute(() -> {
                helper.assertTrue(sheets(press) == 4, "with no pipe it made " + sheets(press) + " sheets and says " + says(press));
                helper.assertTrue(metallic(press.dust()) == 15f && metallic(tank.held()) == 4f,
                        "four sheets for one dust of 20 left " + metallic(press.dust()) + " in the press and " + metallic(tank.held()) + " in the tank");
                clear(level, pos, pos.east());
            }).thenSucceed();
        });
    }

    /** Eight things for two dust, then it waits and says so; the part of a dust stays in the tank, and dust put there sets it going again. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPressStopsAsItsDustTankRunsDryAndLosesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_755_040, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            PoweredPressBlockEntity press = press(level, pos);
            DustTankBlockEntity tank = tank(level, pos.below(), Map.of(DustKinds.METALLIC, 2.5f));
            ingots(press, 4);
            helper.startSequence().thenIdle(stroke() + 3).thenExecute(() -> ingots(press, 4)).thenIdle(stroke() + 3).thenExecute(() -> ingots(press, 4))
                    .thenIdle(stroke() + 12).thenExecute(() -> {
                        helper.assertTrue(sheets(press) == 8 && count(press, Items.IRON_INGOT) == 4, "for 2.5 dust it made " + sheets(press) + " sheets");
                        helper.assertTrue(metallic(press.dust()) == 0f && press.paid() == 0 && metallic(tank.held()) == 0.5f,
                                "dry, the press holds " + metallic(press.dust()) + " and the tank " + metallic(tank.held()));
                        helper.assertTrue(says(press).endsWith("press.no_dust"), "dry, it says " + says(press));
                        String line = net.minecraft.locale.Language.getInstance().getOrDefault(says(press));
                        helper.assertTrue(line.contains("Dust Tank touching it"), "it does not say a tank would do: " + line);
                        tank.dustSource().give(Map.of(DustKinds.METALLIC, 1f), false);
                    }).thenIdle(stroke() + 12).thenExecute(() -> {
                        helper.assertTrue(sheets(press) == 12, "with dust in its tank again it says " + says(press));
                        helper.assertTrue(metallic(press.dust()) == 0f && metallic(tank.held()) == 0.5f, "the last stroke left " + metallic(tank.held()) + " in the tank");
                        clear(level, pos, pos.below());
                    }).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPressLeavesOtherDustInItsTank(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_755_080, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            PoweredPressBlockEntity press = press(level, pos);
            DustTankBlockEntity tank = tank(level, pos.above(), Map.of(DustKinds.ICE, 50f, DustKinds.CARBON, 50f));
            ingots(press, 4);
            helper.startSequence().thenIdle(stroke() + 12).thenExecute(() -> {
                helper.assertTrue(sheets(press) == 0 && press.status().equals(PressRules.NO_DUST), "on Ice and Carbon dust it is " + press.status());
                helper.assertTrue(press.dust().total() == 0f && tank.held().total() == 100f, "it took " + press.dust().amounts());
                tank.dustSource().give(Map.of(DustKinds.METALLIC, 1f), false);
            }).thenIdle(stroke() + 12).thenExecute(() -> {
                helper.assertTrue(sheets(press) == 4 && metallic(tank.held()) == 0f, "with Metallic dust among them it made " + sheets(press));
                helper.assertTrue(tank.held().get(DustKinds.ICE) == 50f && tank.held().get(DustKinds.CARBON) == 50f, "the tank is left with " + tank.held().amounts());
                clear(level, pos, pos.above());
            }).thenSucceed();
        });
    }

    /** The first draws all it has room for, the second what is left; two sheets' worth is used and the rest is all there. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoPressesShareADustTankWithoutDoubling(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_755_120, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DustTankBlockEntity tank = tank(level, pos, Map.of(DustKinds.METALLIC, 20f));
            PoweredPressBlockEntity one = press(level, pos.west()), other = press(level, pos.east());
            ingots(one, 4);
            ingots(other, 4);
            helper.startSequence().thenIdle(stroke() + 3).thenExecute(() -> {
                helper.assertTrue(sheets(one) == 4 && sheets(other) == 4, "they made " + sheets(one) + " and " + sheets(other) + " sheets");
                float left = metallic(tank.held()) + metallic(one.dust()) + metallic(other.dust());
                helper.assertTrue(left == 18f && metallic(tank.held()) == 0f, "of 20 dust, two used, " + metallic(tank.held()) + " in the tank, "
                        + metallic(one.dust()) + " and " + metallic(other.dust()) + " in the presses are left");
                clear(level, pos, pos.west(), pos.east());
            }).thenSucceed();
        });
    }

    /** A Create pump and pipe, from a tank that does not touch it. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPipeStillFeedsAPress(GameTestHelper helper) {
        BlockPos from = new BlockPos(1_755_160, 80, 0);
        BlockPos pump = from.east(), pipe = pump.east(), pos = pipe.east(), cog = pump.below(), motor = cog.east();
        TestAreas.inLoadedArea(helper, from.east(2), 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DustTankBlockEntity tank = tank(level, from, Map.of(DustKinds.METALLIC, 40f));
            PoweredPressBlockEntity press = press(level, pos);
            level.setBlock(pipe, AllBlocks.FLUID_PIPE.getDefaultState(), 3);
            level.setBlock(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.EAST), 3);
            level.setBlock(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.X), 3);
            level.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.WEST), 3);
            ingots(press, 4);
            helper.succeedWhen(() -> {
                helper.assertTrue(sheets(press) == 4, "piped, it holds " + metallic(press.dust()) + " dust and says " + says(press));
                float left = metallic(tank.held()) + metallic(press.dust());
                helper.assertTrue(metallic(tank.held()) < 39f && left <= 39.001f, "of 40 dust, one used, " + left + " is left"); // some may be in the pipe
                clear(level, pump, pipe, motor, cog, pos, from);
            });
        });
    }

    /** A look beside a block whose neighbour's chunk is not loaded finds nothing and loads nothing. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLookForDustTanksLoadsNoChunk(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        BlockPos far = new BlockPos(1_755_400, 80, 0);
        WaitSpots.waitsOn(helper, level, far, "a chunk nothing holds");
        helper.assertTrue(!level.isLoaded(far), "something holds the far chunk");
        helper.assertTrue(DustLinks.touching(level, far).isEmpty(), "it found a tank in a chunk that is not loaded");
        helper.assertTrue(!level.isLoaded(far), "the look loaded the chunk");
        helper.succeed();
    }
}
