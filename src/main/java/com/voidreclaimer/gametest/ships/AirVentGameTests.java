package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.AirReadout;
import com.voidreclaimer.gametest.GameTestFilter;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.hull.air.AirVentBlock;
import com.voidreclaimer.hull.air.AirVentBlockEntity;
import com.voidreclaimer.hull.air.AirVentMode;
import com.voidreclaimer.hull.air.RoomGas;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Air Vent and its room's air: what goes in is there once, whatever happens to the room or its vents. Aboard a station:
 * {@code RemovalPathsGameTests}. Full is 100 mB a block, the config's default.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class AirVentGameTests {
    private static final IFluidHandler.FluidAction DO = IFluidHandler.FluidAction.EXECUTE;

    private static void air(ServerLevel level, BlockPos at) {
        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void wall(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.HULL.get(HullGrade.STANDARD.name()).block().get().defaultBlockState(), 3);
    }

    /** A new vent, empty. */
    static AirVentBlockEntity vent(ServerLevel level, BlockPos at, Direction facing) {
        air(level, at);
        level.setBlock(at, ModBlocks.AIR_VENT.get().defaultBlockState().setValue(AirVentBlock.FACING, facing), 3);
        return (AirVentBlockEntity) level.getBlockEntity(at);
    }

    static int fill(AirVentBlockEntity vent, RoomGas gas, int amount) {
        return vent.handler(null).fill(gas.stack(amount), DO);
    }

    private static int drain(AirVentBlockEntity vent, int amount) {
        return vent.handler(null).drain(amount, DO).getAmount();
    }

    /** What the vent says of its room: how it is, its size, its oxygen, its carbon dioxide and the vents that share it. */
    static String says(AirVentBlockEntity vent) {
        AirVentBlockEntity.Air air = vent.air();
        return air.status() + " " + air.size() + ": " + air.oxygen() + " + " + air.carbonDioxide() + ", " + air.vents();
    }

    private static void check(GameTestHelper helper, String when, AirVentBlockEntity vent, String wanted) {
        helper.assertTrue(says(vent).equals(wanted), when + " it says " + says(vent) + ", not " + wanted);
    }

    private static String lines(AirVentBlockEntity vent) {
        List<Component> lines = new ArrayList<>();
        vent.addMachineLines(lines);
        return lines.stream().map(Component::getString).toList().toString();
    }

    /**
     * From a tank right behind it, it fills its closed room up to the brim and no further, and set to drain it puts all of it back. A filter
     * takes only its own gas. It never takes water.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aVentFillsItsRoomFromATankAndDrainsItBack(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_980_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            BlockPos behind = floor.north();
            air(level, behind);
            level.setBlock(behind, AllBlocks.FLUID_TANK.getDefaultState(), 3);
            AirVentBlockEntity vent = vent(level, floor, Direction.SOUTH);
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, behind, null);
            helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, floor, Direction.NORTH) != null
                    && level.getCapability(Capabilities.FluidHandler.BLOCK, floor, Direction.SOUTH) == null, "a pipe reaches its room by another side than its back");
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> {
                        check(helper, "a new room's vent:", vent, "closed 6: 0 + 0, 1");
                        helper.assertTrue(vent.handler(null).fill(new FluidStack(Fluids.WATER, 100), DO) == 0, "it took water");
                        helper.assertTrue(tank.fill(RoomGas.OXYGEN.stack(1000), DO) == 1000, "the tank took no oxygen");
                    })
                    .thenIdle(3)
                    .thenExecute(() -> helper.assertTrue(vent.air().oxygen() <= 100, "within 3 ticks " + vent.air().oxygen() + " mB went in, over its rate"))
                    .thenWaitUntil(() -> helper.assertTrue(vent.air().oxygen() == 600, "the room has " + says(vent)))
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertTrue(vent.air().oxygen() == 600 && tank.getFluidInTank(0).getAmount() == 400,
                                "full, the room has " + says(vent) + " and the tank " + tank.getFluidInTank(0).getAmount());
                        helper.assertTrue(lines(vent).contains("Room size: 6, full at 600 mB") && lines(vent).contains("Oxygen: 600 mB (100%)")
                                && lines(vent).contains("Carbon dioxide: 0 mB (0%)"), "its goggles say " + lines(vent));
                        vent.setMode(AirVentMode.DRAIN_CARBON_DIOXIDE);
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertTrue(vent.air().oxygen() == 600, "set to carbon dioxide alone it let oxygen out: " + says(vent));
                        vent.setMode(AirVentMode.DRAIN_OXYGEN);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(vent.air().oxygen() == 0, "draining, the room has " + says(vent)))
                    .thenExecute(() -> {
                        int back = tank.getFluidInTank(0).getAmount();
                        AirlockRooms.clear(level, floor);
                        helper.assertTrue(back == 1000, "of 1000 mB the tank has " + back + " again");
                    })
                    .thenSucceed();
        });
    }

    /** A real pipe through the wall behind it, with a pump, fills the room, and the vent closes the hole the pipe goes through. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPumpFillsARoomThroughAVent(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_981_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor.east(4), 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity vent = vent(level, floor.east(2), Direction.WEST);
            BlockPos tank = pump(level, floor, Direction.WEST, false);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).fill(RoomGas.OXYGEN.stack(4000), DO))
                    .thenWaitUntil(() -> helper.assertTrue(vent.air().closed() && vent.air().oxygen() == 600, "the room has " + says(vent)))
                    .thenExecute(() -> {
                        int left = stored(level, tank);
                        clearPump(level, floor);
                        helper.assertTrue(left == 3400, "with 600 of 4000 mB in the room the tank has " + left);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A pump on the floor's row east of the room, its tank past it and its pipe through the east wall, turned by a motor at 128 RPM. With
     * {@code both} the pipe goes up to a second hole in the wall. Vents stand at the holes already. The tank's place.
     */
    private static BlockPos pump(ServerLevel level, BlockPos floor, Direction flow, boolean both) {
        BlockPos pipe = floor.east(3), pump = pipe.east(), tank = pump.east(), cog = pump.below();
        for (BlockPos at : List.of(pump, tank, cog, cog.east())) {
            air(level, at);
        }
        level.setBlock(tank, AllBlocks.FLUID_TANK.getDefaultState(), 3);
        List<BlockPos> pipes = both ? List.of(pipe.above(), pipe) : List.of(pipe);
        for (BlockPos at : pipes) {
            level.setBlock(at, AllBlocks.FLUID_PIPE.getDefaultState(), 3);
        }
        level.setBlock(pump, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, flow), 3);
        for (BlockPos at : pipes) {
            level.setBlock(at, AllBlocks.FLUID_PIPE.get().updateBlockState(level.getBlockState(at), Direction.WEST, null, level, at), 3);
        }
        level.setBlock(cog, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.X), 3);
        level.setBlock(cog.east(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.WEST), 3);
        return tank;
    }

    private static void clearPump(ServerLevel level, BlockPos floor) {
        BlockPos pump = floor.east(4);
        for (BlockPos at : List.of(pump.below().east(), pump.below(), pump, floor.east(3), floor.east(3).above(), pump.east(), floor.west())) {
            air(level, at);
        }
        AirlockRooms.clear(level, floor);
    }

    private static int stored(ServerLevel level, BlockPos tank) {
        return level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).getFluidInTank(0).getAmount();
    }

    /**
     * Two vents of one room on one pump's pipe: at the brim each is asked before either is filled, and what they promise together is what leaves
     * the tank. All of it is in the room or a tank, every tick, as the room fills up and while a third vent lets gas out into another tank.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void twoVentsOnOnePipeLoseNothingAtTheBrim(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_981_000, 200, 400);
        TestAreas.inLoadedArea(helper, floor.east(2), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity low = vent(level, floor.east(2), Direction.WEST);
            AirVentBlockEntity high = vent(level, floor.east(2).above(), Direction.WEST);
            BlockPos tank = pump(level, floor, Direction.WEST, true);
            BlockPos other = floor.west();
            int[] most = {0};
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        // Three, so that the last of the room is less than the two are offered.
                        helper.assertTrue(fill(low, RoomGas.OXYGEN, 3) == 3, "the room took no gas: " + says(low));
                        level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null).fill(RoomGas.OXYGEN.stack(4000), DO);
                    })
                    .thenWaitUntil(() -> {
                        helper.assertTrue(low.air().oxygen() + stored(level, tank) == 4003, "of 4003 mB the room has " + says(low) + " and the tank " + stored(level, tank));
                        helper.assertTrue(low.air().oxygen() >= 600 && low.held(RoomGas.OXYGEN) > 3 && high.held(RoomGas.OXYGEN) > 0, "the room has " + says(low));
                    })
                    .thenExecuteFor(20, () -> helper.assertTrue(low.air().oxygen() + stored(level, tank) == 4003 && low.air().oxygen() < 700,
                            "full, of 4003 mB the room has " + says(low) + " and the tank " + stored(level, tank)))
                    .thenExecute(() -> {
                        vent(level, floor, Direction.EAST).setMode(AirVentMode.DRAIN_OXYGEN);
                        air(level, other);
                        level.setBlock(other, AllBlocks.FLUID_TANK.getDefaultState(), 3);
                    })
                    .thenExecuteFor(100, () -> {
                        most[0] = Math.max(most[0], stored(level, other));
                        helper.assertTrue(low.air().closed() && low.air().oxygen() + stored(level, tank) + stored(level, other) == 4003, "with a third draining, of 4003 mB the room has "
                                + says(low) + " and the tanks " + stored(level, tank) + " and " + stored(level, other));
                    })
                    .thenExecute(() -> {
                        clearPump(level, floor);
                        helper.assertTrue(most[0] >= 1000, "the third vent let out only " + most[0] + " mB in 100 ticks");
                    })
                    .thenSucceed();
        });
    }

    /** What a vent promises a pipe it takes in that tick, even if another vent has filled the room since; but once, and not a tick later. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVentKeepsItsPromiseOnceAndThatTickOnly(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_982_000, 200, 400);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity one = vent(level, floor, Direction.UP);
            AirVentBlockEntity two = vent(level, floor.east(2), Direction.UP);
            FluidStack flow = RoomGas.OXYGEN.stack(64);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertTrue(fill(one, RoomGas.OXYGEN, 580) == 580, "the room took less than it was given: " + says(one));
                        helper.assertTrue(one.handler(null).fill(flow, IFluidHandler.FluidAction.SIMULATE) == 20 && two.handler(null).fill(flow, IFluidHandler.FluidAction.SIMULATE) == 20,
                                "asked with 580 of 600 mB in, a vent promised another amount than 20");
                        helper.assertTrue(fill(one, RoomGas.OXYGEN, 20) == 20 && fill(two, RoomGas.OXYGEN, 20) == 20, "a vent broke its promise: " + says(one));
                        helper.assertTrue(fill(one, RoomGas.OXYGEN, 20) == 0 && fill(two, RoomGas.OXYGEN, 20) == 0, "a vent kept one promise twice: " + says(one));
                        check(helper, "both promises kept,", two, "closed 6: 620 + 0, 2");
                        one.setMode(AirVentMode.DRAIN_OXYGEN);
                        helper.assertTrue(drain(one, 40) == 40, "the room let out less than 40");
                        one.setMode(AirVentMode.FILL);
                        helper.assertTrue(one.handler(null).fill(flow, IFluidHandler.FluidAction.SIMULATE) == 20 && fill(two, RoomGas.OXYGEN, 20) == 20, "the room had no room for 20: " + says(one));
                    })
                    .thenIdle(1)
                    .thenExecute(() -> {
                        int late = fill(one, RoomGas.OXYGEN, 20);
                        AirlockRooms.clear(level, floor);
                        helper.assertTrue(late == 0, "a tick later a full room took " + late + " on an old promise");
                    })
                    .thenSucceed();
        });
    }

    /** A pump the other way draws a room's oxygen into its tank, all of it and no more. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPumpDrainsARoomThroughAVent(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_981_000, 200, 800);
        TestAreas.inLoadedArea(helper, floor.east(2), 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity vent = vent(level, floor.east(2), Direction.WEST);
            BlockPos tank = pump(level, floor, Direction.EAST, false);
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        helper.assertTrue(fill(vent, RoomGas.OXYGEN, 500) == 500 && fill(vent, RoomGas.CARBON_DIOXIDE, 50) == 50, "the room took less than it was given: " + says(vent));
                        vent.setMode(AirVentMode.DRAIN_OXYGEN);
                    })
                    .thenWaitUntil(() -> {
                        helper.assertTrue(vent.air().oxygen() + stored(level, tank) == 500, "of 500 mB the room has " + says(vent) + " and the tank " + stored(level, tank));
                        helper.assertTrue(vent.air().oxygen() == 0, "the room has " + says(vent));
                    })
                    .thenExecute(() -> {
                        String said = says(vent) + ", tank " + stored(level, tank);
                        clearPump(level, floor);
                        helper.assertTrue(said.equals("closed 6: 0 + 50, 1, tank 500"), "drained, it says " + said);
                    })
                    .thenSucceed();
        });
    }

    /**
     * Two vents of one room tell the same air, counted once, and fill it to one brim. One lets out what the other let in. One that is broken
     * hands what it held to the other; the last takes the room's air with it, and a new one starts with none.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void twoVentsShareOneRoomsAir(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_982_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity one = vent(level, floor, Direction.UP);
            BlockPos other = floor.offset(2, 1, 0);
            helper.startSequence()
                    .thenIdle(10)
                    // Placed later, it is known to the first at once, not at that one's next look: until then the two would fill the room twice.
                    .thenExecute(() -> vent(level, other, Direction.DOWN))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        AirVentBlockEntity two = (AirVentBlockEntity) level.getBlockEntity(other);
                        helper.assertTrue(fill(one, RoomGas.OXYGEN, 200) == 200 && fill(two, RoomGas.CARBON_DIOXIDE, 100) == 100, "a vent took less than it was given");
                        check(helper, "filled from both, the first:", one, "closed 6: 200 + 100, 2");
                        check(helper, "filled from both, the second:", two, "closed 6: 200 + 100, 2");
                        helper.assertTrue(lines(two).contains("Air Vents sharing it: 2"), "its goggles say " + lines(two));
                        String read = String.join("\n", AirReadout.lines(level, floor.getCenter()));
                        helper.assertTrue(read.contains("Closed room, size 6: 200 mB oxygen and 100 mB carbon dioxide of 600, vents 2") && read.contains("holds 200 oxygen, 0 carbon")
                                && read.contains("holds 0 oxygen, 100 carbon") && read.lines().count() == 3, "debug air says " + read);
                        helper.assertTrue(fill(two, RoomGas.OXYGEN, 1000) == 300, "with 300 of 600 mB in it took another amount than 300: " + says(two));
                        helper.assertTrue(one.held(RoomGas.OXYGEN) == 200 && two.held(RoomGas.OXYGEN) == 300, "the first holds " + one.held(RoomGas.OXYGEN));
                        one.setMode(AirVentMode.DRAIN);
                        helper.assertTrue(drain(two, 100) == 0, "one that fills let gas out");
                        helper.assertTrue(drain(one, 350) == 350, "the first let out another amount than 350");
                        helper.assertTrue(one.held(RoomGas.OXYGEN) == 0 && two.held(RoomGas.OXYGEN) == 150, "it took another's share before its own");
                        check(helper, "after 350 went out by the first, the second:", two, "closed 6: 150 + 100, 2");
                        air(level, other);
                        helper.assertTrue(one.held(RoomGas.OXYGEN) == 150 && one.held(RoomGas.CARBON_DIOXIDE) == 100, "handed over, the first holds "
                                + one.held(RoomGas.OXYGEN) + " and " + one.held(RoomGas.CARBON_DIOXIDE));
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        check(helper, "with the second broken the first:", one, "closed 6: 150 + 100, 1");
                        air(level, floor);
                        vent(level, other, Direction.DOWN);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        AirVentBlockEntity fresh = (AirVentBlockEntity) level.getBlockEntity(other);
                        String said = says(fresh);
                        AirlockRooms.clear(level, floor);
                        helper.assertTrue(said.equals("closed 6: 0 + 0, 1"), "a new vent, the last one gone before it, says " + said);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A wall across a room leaves each side what its own vent holds; a side left with more than its fill keeps it and takes no more. The wall
     * gone, the airs are one again, and nothing was made or lost.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aWallSplitsARoomsAirAndBreakingItJoinsIt(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_983_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor, 7, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 5, 1, 1);
            AirVentBlockEntity west = vent(level, floor, Direction.UP);
            AirVentBlockEntity east = vent(level, floor.east(4), Direction.UP);
            BlockPos middle = floor.east(2);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertTrue(fill(west, RoomGas.OXYGEN, 300) == 300 && fill(east, RoomGas.OXYGEN, 100) == 100, "a vent took less than it was given");
                        check(helper, "whole, the west vent:", west, "closed 5: 400 + 0, 2");
                        wall(level, middle);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(west.air().size() == 2 && east.air().size() == 2, "the wall stands and they say " + says(west) + " and " + says(east)))
                    .thenExecute(() -> {
                        check(helper, "split, the west vent:", west, "closed 2: 300 + 0, 1");
                        check(helper, "split, the east vent:", east, "closed 2: 100 + 0, 1");
                        helper.assertTrue(fill(west, RoomGas.OXYGEN, 50) == 0, "a room over its fill took more");
                        helper.assertTrue(fill(east, RoomGas.CARBON_DIOXIDE, 500) == 100, "a room with 100 of 200 mB in took another amount than 100");
                        air(level, middle);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(west.air().size() == 5 && east.air().size() == 5, "the wall is gone and they say " + says(west) + " and " + says(east)))
                    .thenExecute(() -> {
                        String both = says(west) + " / " + says(east);
                        AirlockRooms.clear(level, floor);
                        helper.assertTrue(both.equals("closed 5: 400 + 100, 2 / closed 5: 400 + 100, 2"), "joined again they say " + both);
                    })
                    .thenSucceed();
        });
    }

    /** With a hole in the wall it keeps its air, lets none in or out and says where the hole is; shut again, the room is as it was. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aHoledRoomKeepsItsAirAndNamesTheHole(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_984_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity vent = vent(level, floor, Direction.UP);
            BlockPos hole = floor.offset(2, 1, -1);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertTrue(fill(vent, RoomGas.OXYGEN, 250) == 250 && fill(vent, RoomGas.CARBON_DIOXIDE, 50) == 50, "it took less than it was given");
                        air(level, hole);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(vent.air().status().equals(AirVentBlockEntity.OPEN), "with a hole it says " + says(vent)))
                    .thenExecute(() -> {
                        check(helper, "with a hole", vent, "open 0: 250 + 50, 1");
                        String at = "Not closed: hole near " + hole.getX() + " " + hole.getY() + " " + hole.getZ() + ", or over 4096 blocks big";
                        helper.assertTrue(lines(vent).contains(at) && lines(vent).contains("Kept until it is closed: 250 mB oxygen, 50 mB carbon dioxide"),
                                "with a hole at " + hole.toShortString() + " its goggles say " + lines(vent));
                        helper.assertTrue(fill(vent, RoomGas.OXYGEN, 50) == 0, "a room with a hole took gas");
                        vent.setMode(AirVentMode.DRAIN);
                        helper.assertTrue(drain(vent, 50) == 0, "a room with a hole let gas out to a pipe");
                        wall(level, hole);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(vent.air().closed(), "shut again it says " + says(vent)))
                    .thenExecute(() -> {
                        String said = says(vent);
                        AirlockRooms.clear(level, floor);
                        helper.assertTrue(said.equals("closed 6: 250 + 50, 1"), "shut again it says " + said);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A room over four chunks with a vent at each end: with the far one not loaded nothing goes in or out by the near one, and with it back the
     * room has what it had.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "air_vent_half_loaded")
    public static void aHalfLoadedRoomLetsNoAirInOrOut(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_985_000 + 8, 200, 4);
        int length = 60;
        TestAreas.inLoadedArea(helper, floor, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos far = floor.east(length - 1);
            ChunkPos near = new ChunkPos(floor);
            ChunkPos end = new ChunkPos(far);
            for (int x = near.x + 1; x <= end.x + 1; x++) {
                level.setChunkForced(x, near.z, true);
            }
            GameTestFilter.keepSaving(near.toLong());
            for (int x = near.x + 1; x <= end.x + 1; x++) {
                GameTestFilter.keepSaving(ChunkPos.asLong(x, near.z));
            }
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(level.shouldTickBlocksAt(end.toLong()), "the far chunk does not tick yet"))
                    .thenExecute(() -> {
                        AirlockRooms.shell(level, floor, length, 1, 1);
                        vent(level, floor, Direction.UP);
                        vent(level, far, Direction.UP);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        AirVentBlockEntity vent = (AirVentBlockEntity) level.getBlockEntity(floor);
                        helper.assertTrue(fill(vent, RoomGas.OXYGEN, 300) == 300 && fill((AirVentBlockEntity) level.getBlockEntity(far), RoomGas.OXYGEN, 400) == 400, "a vent took less than it was given");
                        check(helper, "whole", vent, "closed 60: 700 + 0, 2");
                        for (int x = near.x + 1; x <= end.x + 1; x++) {
                            level.setChunkForced(x, near.z, false);
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!level.isLoaded(far), "the far chunk is still loaded"))
                    .thenExecute(() -> {
                        AirVentBlockEntity vent = (AirVentBlockEntity) level.getBlockEntity(floor);
                        check(helper, "half loaded", vent, "unloaded 0: 300 + 0, 1");
                        helper.assertTrue(fill(vent, RoomGas.OXYGEN, 50) == 0, "a half loaded room took gas");
                    })
                    // Past its next look, which meets the chunk that isn't there.
                    .thenIdle(AirVentBlockEntity.LOOK_EVERY + 5)
                    .thenExecute(() -> {
                        AirVentBlockEntity vent = (AirVentBlockEntity) level.getBlockEntity(floor);
                        check(helper, "half loaded and looked at", vent, "unloaded 0: 300 + 0, 1");
                        helper.assertTrue(lines(vent).contains("Part of this room isn't loaded"), "its goggles say " + lines(vent));
                        for (int x = near.x + 1; x <= end.x + 1; x++) {
                            level.setChunkForced(x, near.z, true);
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(level.isLoaded(far) && level.getBlockEntity(floor) instanceof AirVentBlockEntity vent && vent.air().closed(), "the room is not whole again"))
                    .thenExecute(() -> {
                        String said = says((AirVentBlockEntity) level.getBlockEntity(floor));
                        AirlockRooms.shell(level, floor, length, 1, 1);
                        for (BlockPos at : BlockPos.betweenClosed(floor.offset(-1, -1, -1), floor.offset(length, 1, 1))) {
                            level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                        }
                        helper.assertTrue(said.equals("closed 60: 700 + 0, 2"), "with all of it back it says " + said);
                    })
                    .thenSucceed();
        });
    }

    /** Create's wrench sets the next of the four things it does, whatever side it is held to, and turns nothing and loses nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWrenchSetsWhatAVentDoes(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_986_000, 200, 0);
        TestAreas.inLoadedArea(helper, floor, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 3, 2, 1);
            AirVentBlockEntity vent = vent(level, floor, Direction.SOUTH);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
            helper.runAfterDelay(3, () -> {
                fill(vent, RoomGas.OXYGEN, 100);
                for (AirVentMode wanted : List.of(AirVentMode.DRAIN, AirVentMode.DRAIN_OXYGEN, AirVentMode.DRAIN_CARBON_DIOXIDE, AirVentMode.FILL)) {
                    player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(floor.getCenter(), Direction.UP, floor, false)));
                    helper.assertTrue(vent.mode() == wanted && level.getBlockState(floor).getValue(AirVentBlock.FACING) == Direction.SOUTH && level.getBlockEntity(floor) == vent
                            && vent.held(RoomGas.OXYGEN) == 100, "wrenched to " + wanted + " it is " + level.getBlockState(floor) + " with " + says(vent));
                }
                player.discard();
                AirlockRooms.clear(level, floor);
                helper.succeed();
            });
        });
    }

    private static final BlockPos RESTART_SPOT = new BlockPos(1_986_000, 200, 400);

    /** A restart leaves each vent what it held, so the room has the same air, counted once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRoomsAirOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, true);
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 5, () -> {
            AirlockRooms.shell(level, RESTART_SPOT, 3, 2, 1);
            AirVentBlockEntity one = vent(level, RESTART_SPOT, Direction.UP);
            AirVentBlockEntity two = vent(level, RESTART_SPOT.east(2), Direction.UP);
            one.setMode(AirVentMode.FILL);
            helper.runAfterDelay(3, () -> {
                fill(one, RoomGas.OXYGEN, 210);
                fill(two, RoomGas.OXYGEN, 40);
                fill(two, RoomGas.CARBON_DIOXIDE, 90);
                two.setMode(AirVentMode.DRAIN_CARBON_DIOXIDE);
                check(helper, "before the restart", one, "closed 6: 250 + 90, 2");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRoomsAirOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        level.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.isLoaded(RESTART_SPOT) && level.getBlockEntity(RESTART_SPOT) instanceof AirVentBlockEntity vent && vent.air().closed(),
                        "the vent is not back, or its room isn't closed"))
                .thenExecute(() -> {
                    AirVentBlockEntity one = (AirVentBlockEntity) level.getBlockEntity(RESTART_SPOT);
                    AirVentBlockEntity two = (AirVentBlockEntity) level.getBlockEntity(RESTART_SPOT.east(2));
                    check(helper, "after the restart", one, "closed 6: 250 + 90, 2");
                    helper.assertTrue(one.held(RoomGas.OXYGEN) == 210 && two.held(RoomGas.OXYGEN) == 40 && two.held(RoomGas.CARBON_DIOXIDE) == 90
                            && two.mode() == AirVentMode.DRAIN_CARBON_DIOXIDE, "after the restart they hold " + one.held(RoomGas.OXYGEN) + " and " + two.held(RoomGas.OXYGEN));
                    AirlockRooms.clear(level, RESTART_SPOT);
                    level.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, false);
                })
                .thenSucceed();
    }
}
