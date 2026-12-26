package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.SharedCharge;
import com.voidreclaimer.hull.StrappedTankBlock;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What crosses by itself between a station and a vessel its Docking Clamp holds, apart from what the clamp itself passes on. A
 * docked vessel is blocks of the station's plot ({@code station/DockedShip}), so what touches works as in one build and what does not touch
 * does not. Run with a Docking Clamp only: a Docking Collar and a Hangar Cradle dock through the same {@code DockedShip}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockCrossingGameTests {
    /** What the station's tank, or a full Hull Battery, starts with. */
    private static final int WATER = 4_000, POWER = 100_000;

    // Places from the station's Anchor. The clamp's face, and so the seam between the two, is between z 2 and z 3.
    private static final BlockPos CLAMP = new BlockPos(0, 0, 2);
    private static final BlockPos STATION_TANK = new BlockPos(-1, 0, 0);
    private static final BlockPos PUMP = new BlockPos(-1, 0, 1);
    private static final BlockPos PIPE = new BlockPos(-1, 0, 2);
    private static final BlockPos COG = new BlockPos(-1, -1, 1);
    private static final BlockPos MOTOR = new BlockPos(-1, -1, 0);
    private static final BlockPos STATION_BATTERY = new BlockPos(1, 0, 1);
    private static final BlockPos PLATE = new BlockPos(1, 0, 2);

    private DockCrossingGameTests() {}

    /**
     * A plain block between the station's pipe and the vessel's tank, and between its Wired Plate and the vessel's Hull Battery: with the pump
     * running and the plate charged, nothing goes across, though the clamp holds the vessel. The plate touches the clamp too, which would
     * charge the vessel ({@code DockChargeGameTests}), so a computer has stopped the clamp.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void nothingCrossesToADockedVesselThatTheStationsPipeAndPlateDoNotTouch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_939_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            BlockPos tank = new BlockPos(-1, 0, 4), battery = new BlockPos(1, 0, 4);
            Map<BlockPos, BlockState> vessel = hull();
            vessel.put(new BlockPos(-1, 0, 3), Blocks.STONE.defaultBlockState());
            vessel.put(new BlockPos(1, 0, 3), Blocks.STONE.defaultBlockState());
            vessel.put(tank, ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState());
            vessel.put(battery, ModBlocks.HULL_BATTERY.get().defaultBlockState());
            Rig rig = new Rig(helper, pos, DockCrossingGameTests::supplies, vessel);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.supply();
                        rig.dock();
                        rig.entity(CLAMP, DockingClampBlockEntity.class).setFills(false);
                        rig.motor(true);
                    })
                    .thenWaitUntil(() -> {
                        PlotTicks.assertTicks(helper, rig.space, "the pump and the batteries", rig.at(PUMP), rig.at(STATION_BATTERY), rig.at(battery));
                        helper.assertTrue(rig.pumpSpeed() != 0, "the pump does not turn");
                        helper.assertTrue(rig.charge(PLATE).storedEnergy() > 0, "the station's battery has not charged its plate");
                    })
                    .thenExecuteAfter(80, () -> {
                        helper.assertTrue(rig.pumpSpeed() != 0, "the pump stopped");
                        same(helper, 0, rig.tank(tank).share().getAmount(), "mB in the vessel's tank");
                        same(helper, 0, rig.charge(battery).storedEnergy(), "FE in the vessel's battery");
                        same(helper, WATER, rig.tank(STATION_TANK).share().getAmount(), "mB in the station's tank");
                        same(helper, POWER, rig.charge(STATION_BATTERY).storedEnergy() + rig.charge(PLATE).storedEnergy(), "FE in the station's battery and plate");
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /**
     * The station's pipe ends at the vessel's tank and its Wired Plate touches the vessel's Hull Battery: the pump fills the tank and the plate
     * charges the battery, as in one build, and nothing is made or lost on the way or as the vessel leaves with it. Power goes either way,
     * towards the emptier battery: today's behaviour, which a clamp set to fill has to reckon with.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void waterAndPowerCrossToADockedVesselWhereTheTwoTouchAndNoneIsMadeOrLost(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_940_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            BlockPos tank = new BlockPos(-1, 0, 3), battery = new BlockPos(1, 0, 3);
            Map<BlockPos, BlockState> vessel = hull();
            vessel.put(tank, ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState());
            vessel.put(battery, ModBlocks.HULL_BATTERY.get().defaultBlockState());
            Rig rig = new Rig(helper, pos, DockCrossingGameTests::supplies, vessel);
            int[] left = new int[2];
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        rig.supply();
                        rig.dock();
                        rig.motor(true);
                    })
                    .thenWaitUntil(() -> {
                        PlotTicks.assertTicks(helper, rig.space, "the pump and the batteries", rig.at(PUMP), rig.at(STATION_BATTERY), rig.at(battery));
                        int water = rig.tank(tank).share().getAmount(), power = rig.charge(battery).storedEnergy();
                        helper.assertTrue(water >= 200 && power >= 5_000, "only " + water + " mB and " + power + " FE crossed to the vessel");
                    })
                    .thenExecute(() -> {
                        same(helper, WATER, rig.tank(tank).share().getAmount() + rig.tank(STATION_TANK).share().getAmount(), "mB in the two tanks");
                        same(helper, POWER, rig.power(battery), "FE in the batteries and the plate");
                        // The other way round: the vessel's battery full and the station's empty.
                        rig.charge(battery).changeStored(POWER - rig.charge(battery).storedEnergy());
                        rig.charge(STATION_BATTERY).changeStored(-rig.charge(STATION_BATTERY).storedEnergy());
                        rig.charge(PLATE).changeStored(-rig.charge(PLATE).storedEnergy());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.charge(STATION_BATTERY).storedEnergy() >= 5_000,
                            "only " + rig.charge(STATION_BATTERY).storedEnergy() + " FE went from the vessel to the station"))
                    .thenExecute(() -> {
                        same(helper, POWER, rig.power(battery), "FE in the batteries and the plate, the other way round");
                        rig.motor(false);
                        left[0] = rig.tank(tank).share().getAmount();
                        left[1] = rig.charge(battery).storedEnergy();
                        same(helper, WATER, left[0] + rig.tank(STATION_TANK).share().getAmount(), "mB in the two tanks before the vessel leaves");
                        rig.release();
                        same(helper, left[0], rig.aboardVessel(StrappedTankBlockEntity.class).getFirst().share().getAmount(), "mB the vessel left with");
                        same(helper, left[1], rig.aboardVessel(HullBatteryBlockEntity.class).getFirst().storedEnergy(), "FE the vessel left with");
                        same(helper, WATER - left[0], rig.tank(STATION_TANK).share().getAmount(), "mB the station kept");
                        same(helper, POWER - left[1], rig.charge(STATION_BATTERY).storedEnergy() + rig.charge(PLATE).storedEnergy(), "FE the station kept");
                    })
                    .thenExecuteAfter(20, () -> {
                        // Nothing goes across the gap once the vessel has left.
                        same(helper, left[0], rig.aboardVessel(StrappedTankBlockEntity.class).getFirst().share().getAmount(), "mB aboard the vessel a second later");
                        same(helper, left[1], rig.aboardVessel(HullBatteryBlockEntity.class).getFirst().storedEnergy(), "FE aboard the vessel a second later");
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /**
     * Strapped Fuel Tanks end to end across the seam read as one tank while docked, but each piece keeps its own share until something fills or
     * drains the tank: a vessel that docks and leaves has what it came with, and both ends have their domes again.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void strappedTanksThatOnlyTouchWhileDockedPartWithWhatEachHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_941_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = strapped(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> dockStrapped(helper, rig))
                    // Past the tick in which a piece looks at its ends again.
                    .thenWaitUntil(() -> helper.assertTrue(rig.tank(VESSEL_PIECE).getBlockState().getValue(StrappedTankBlock.LOW)
                            && rig.tank(NEAR_PIECE).getBlockState().getValue(StrappedTankBlock.HIGH), "the two tanks do not look joined"))
                    .thenExecute(() -> {
                        rig.release();
                        same(helper, 6_000, rig.aboardVessel(StrappedTankBlockEntity.class).getFirst().share().getAmount(), "mB the vessel left with");
                        same(helper, 1_000, rig.tank(NEAR_PIECE).row().total(), "mB the station kept");
                    })
                    .thenWaitUntil(() -> {
                        helper.assertTrue(!rig.tank(NEAR_PIECE).getBlockState().getValue(StrappedTankBlock.HIGH), "the station's tank is still open where the vessel's was");
                        helper.assertTrue(!rig.aboardVessel(StrappedTankBlockEntity.class).getFirst().getBlockState().getValue(StrappedTankBlock.LOW),
                                "the vessel's tank is still open where the station's was");
                    })
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    /**
     * The same two tanks with a little drained from the station's end while docked: the one tank evens out over its three pieces, so the vessel
     * leaves with a third of all there was. None is made or lost. That the vessel's fuel is shared out is today's behaviour, not a rule
     * ({@code docs/known-issues/dock-what-crosses.md}).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void strappedTanksDrainedWhileDockedPartWithEvenSharesAndNoneIsLost(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_941_000, 200, 3_100);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = strapped(helper, pos);
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        dockStrapped(helper, rig);
                        same(helper, 1_000, rig.tank(FAR_PIECE).handler().drain(1_000, FluidAction.EXECUTE).getAmount(), "mB drained");
                        same(helper, 2_000, rig.tank(VESSEL_PIECE).share().getAmount(), "mB in the vessel's piece after the drain");
                        rig.release();
                        same(helper, 2_000, rig.aboardVessel(StrappedTankBlockEntity.class).getFirst().row().total(), "mB the vessel left with");
                        same(helper, 4_000, rig.tank(NEAR_PIECE).row().total(), "mB the station kept");
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos FAR_PIECE = new BlockPos(1, 0, 1), NEAR_PIECE = new BlockPos(1, 0, 2), VESSEL_PIECE = new BlockPos(1, 0, 3);

    /** A station with a tank two pieces long that ends at the seam, and a vessel with a piece that goes on from it. */
    private static Rig strapped(GameTestHelper helper, BlockPos pos) {
        BlockState along = ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState().setValue(StrappedTankBlock.AXIS, Direction.Axis.Z);
        Map<BlockPos, BlockState> vessel = hull();
        vessel.put(VESSEL_PIECE, along);
        return new Rig(helper, pos, (level, anchor) -> {
            level.setBlockAndUpdate(anchor.offset(FAR_PIECE), along);
            level.setBlockAndUpdate(anchor.offset(NEAR_PIECE), along);
        }, vessel);
    }

    /** 1,000 mB in the station's tank and 6,000 in the vessel's, then docked: one tank of three pieces, with each share where it was. */
    private static void dockStrapped(GameTestHelper helper, Rig rig) {
        fill(helper, rig.tank(NEAR_PIECE), 1_000);
        fill(helper, rig.aboardVessel(StrappedTankBlockEntity.class).getFirst(), 6_000);
        rig.dock();
        StrappedTankBlockEntity.Row row = rig.tank(VESSEL_PIECE).row();
        same(helper, 3, row.pieces().size(), "pieces in the tank while docked");
        same(helper, 7_000, row.total(), "mB in the tank while docked");
        same(helper, 6_000, rig.tank(VESSEL_PIECE).share().getAmount(), "mB in the vessel's piece, docked");
    }

    private static void fill(GameTestHelper helper, StrappedTankBlockEntity tank, int amount) {
        same(helper, amount, tank.handler().fill(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE), "mB filled");
    }

    private static void same(GameTestHelper helper, int expected, int found, String what) {
        helper.assertTrue(expected == found, found + " " + what + ", not " + expected);
    }

    /** The middle row of every vessel here: the stone the clamp takes hold of, and one behind it. */
    private static Map<BlockPos, BlockState> hull() {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        blocks.put(new BlockPos(0, 0, 3), Blocks.STONE.defaultBlockState());
        blocks.put(new BlockPos(0, 0, 4), Blocks.STONE.defaultBlockState());
        return blocks;
    }

    /** A tank, a pump and a pipe up to the seam on one side of the clamp, a battery and a Wired Plate on the other. The pipe is straight, so it opens on nothing else. */
    private static void supplies(ServerLevel level, BlockPos anchor) {
        level.setBlockAndUpdate(anchor.offset(STATION_TANK), ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState());
        level.setBlockAndUpdate(anchor.offset(PIPE), AllBlocks.GLASS_FLUID_PIPE.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        level.setBlockAndUpdate(anchor.offset(PUMP), AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(anchor.offset(COG), AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Z));
        level.setBlockAndUpdate(anchor.offset(STATION_BATTERY), ModBlocks.HULL_BATTERY.get().defaultBlockState());
        level.setBlockAndUpdate(anchor.offset(PLATE), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState());
    }

    /** A station with a Docking Clamp and a vessel whose bow touches its face, not docked yet. Places are counted from the Anchor. */
    private static final class Rig {
        private final GameTestHelper helper;
        private final ServerLevel space;
        private final BlockPos pos;
        private final String station, vessel;

        Rig(GameTestHelper helper, BlockPos pos, java.util.function.BiConsumer<ServerLevel, BlockPos> aboardStation, Map<BlockPos, BlockState> aboardVessel) {
            this.helper = helper;
            this.space = TestPlayers.deepSpace(helper);
            this.pos = pos;
            this.station = "vr_test_" + pos.getX() + "_" + pos.getZ() + "_station";
            this.vessel = "vr_test_" + pos.getX() + "_" + pos.getZ() + "_vessel";
            var built = StationRigs.anchorStation(space.getServer(), space, pos, station, 1, (level, deck) -> {
                level.setBlockAndUpdate(pos.offset(CLAMP), ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH));
                aboardStation.accept(level, pos);
            });
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            aboardVessel.forEach((at, state) -> space.setBlockAndUpdate(pos.offset(at), state));
            List<BlockPos> blocks = aboardVessel.keySet().stream().map(pos::offset).map(BlockPos::immutable).toList();
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, blocks.getFirst(), blocks,
                    new BoundingBox3i(pos.offset(-1, 0, 3), pos.offset(1, 0, 4)));
            helper.assertTrue(ship != null, "no vessel");
            ship.setName(vessel);
        }

        private ServerSubLevel ship(String name) {
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            helper.assertTrue(ship != null, "no ship named " + name);
            return ship;
        }

        /** Where the block {@code from} the Anchor is in the station's plot; a docked vessel's blocks too. */
        BlockPos at(BlockPos from) {
            var anchor = StationRigs.anchorOf(space, station);
            helper.assertTrue(anchor != null, "no Anchor aboard the station");
            return anchor.getBlockPos().offset(from);
        }

        private <T> T entity(BlockPos from, Class<T> type) {
            var found = space.getBlockEntity(at(from));
            helper.assertTrue(type.isInstance(found), "at " + from.toShortString() + " from the Anchor is " + space.getBlockState(at(from)) + ", no " + type.getSimpleName());
            return type.cast(found);
        }

        StrappedTankBlockEntity tank(BlockPos from) {
            return entity(from, StrappedTankBlockEntity.class);
        }

        SharedCharge charge(BlockPos from) {
            return entity(from, SharedCharge.class);
        }

        /** All the power there is while docked, with the vessel's battery at {@code battery}. */
        int power(BlockPos battery) {
            return charge(STATION_BATTERY).storedEnergy() + charge(PLATE).storedEnergy() + charge(battery).storedEnergy();
        }

        float pumpSpeed() {
            return entity(PUMP, com.simibubi.create.content.kinetics.base.KineticBlockEntity.class).getSpeed();
        }

        /** The block entities of one kind aboard the vessel while it is its own ship. */
        <T> List<T> aboardVessel(Class<T> type) {
            List<T> found = StationAssembly.blocksOf(space, ship(vessel)).stream().map(space::getBlockEntity).filter(type::isInstance).map(type::cast).toList();
            helper.assertTrue(!found.isEmpty(), "no " + type.getSimpleName() + " aboard the vessel");
            return found;
        }

        /** Fills the station's tank and battery. */
        void supply() {
            fill(helper, tank(STATION_TANK), WATER);
            charge(STATION_BATTERY).changeStored(POWER - charge(STATION_BATTERY).storedEnergy() - charge(PLATE).storedEnergy());
        }

        /** Sets or takes away the motor that turns the pump: it runs only while docked, or it would pour from the pipe's open end. */
        void motor(boolean on) {
            space.setBlockAndUpdate(at(MOTOR), on ? AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH) : Blocks.AIR.defaultBlockState());
        }

        void dock() {
            Status status = entity(CLAMP, DockingClampBlockEntity.class).dock();
            helper.assertTrue(status == Status.DOCKED, "the vessel did not dock: " + status);
        }

        void release() {
            Status status = entity(CLAMP, DockingClampBlockEntity.class).release();
            helper.assertTrue(status == Status.RELEASED, "the vessel was not let go: " + status);
        }

        void remove() {
            for (String name : List.of(vessel, station)) {
                if (StationGameTests.shipNamed(space, name) != null) {
                    StationRigs.remove(space.getServer(), space, pos, name);
                }
            }
        }
    }
}
