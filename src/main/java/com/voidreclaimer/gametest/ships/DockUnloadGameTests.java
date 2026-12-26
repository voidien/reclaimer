package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.DockFillGameTests.CLAMP;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.SOURCE;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.TANK;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.clamp;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.cube;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.pipe;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.row;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.same;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.says;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.station;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.tank;
import static com.voidreclaimer.gametest.ships.DockFillGameTests.water;

import com.mrh0.createaddition.blocks.connector.base.AbstractConnectorBlock;
import com.mrh0.createaddition.blocks.connector.base.ConnectorMode;
import com.mrh0.createaddition.energy.IWireNode;
import com.mrh0.createaddition.energy.WireType;
import com.mrh0.createaddition.index.CABlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.voidreclaimer.compat.cc.DockingClampPeripheral;
import com.voidreclaimer.display.ReadoutKinds;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.DockFillGameTests.Joined;
import com.voidreclaimer.gametest.ships.DockFillGameTests.Rig;
import com.voidreclaimer.helper.DroneJobs;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.hull.IntakeBlock;
import com.voidreclaimer.hull.IntakeBlockEntity;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockCharge;
import com.voidreclaimer.station.DockFill.State;
import com.voidreclaimer.station.DockHolder;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.DockingCollarBlock;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Docking Clamp, a Docking Collar or a Hangar Cradle that is turned round empties the vessel it holds: a pipe or cable at it takes out of that
 * vessel's own tanks and batteries, to the last drop what they lose, and puts nothing in ({@code station/DockFill}, {@code station/DockCharge}).
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockUnloadGameTests {
    private static final BlockPos PUMP = SOURCE.below(), BESIDE = DockFillGameTests.BESIDE, CABLE = DockChargeGameTests.CABLE, STORE = CABLE.above();

    private DockUnloadGameTests() {}

    /**
     * A pump over a turned clamp draws a docked vessel's tank up into the station's, and nothing of the station's own tank that touches the clamp;
     * let go under the running pump, the flow stops and every drop is in one of the two.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPumpAtATurnedClampEmptiesTheVesselAndNotTheStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_991_000, 200, 3_000), deep = new BlockPos(0, 0, 9);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.pump(station(1));
            station.put(PUMP, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.UP));
            station.put(BESIDE, tank());
            Rig rig = new Rig(helper, pos, station, row(0, 3, 8, Map.of(deep, tank())));
            int[] left = new int[1];
            rig.running(helper.startSequence(), FluidStack.EMPTY).thenExecute(() -> {
                same(helper, 3_000, rig.tank(BESIDE).handler().fill(water(3_000), FluidAction.EXECUTE), "mB put in the station's own tank");
                same(helper, TANK, rig.aboard(0, StrappedTankBlockEntity.class).handler().fill(water(TANK), FluidAction.EXECUTE), "mB put aboard");
                rig.clamp(CLAMP).setUnloads(true);
            }).thenExecuteAfter(40, () -> {
                same(helper, 0, rig.tank(SOURCE).share().getAmount(), "mB drawn up with nothing docked");
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> helper.assertTrue(rig.tank(SOURCE).share().getAmount() >= 1_000, "only " + rig.tank(SOURCE).share().getAmount() + " mB reached the station's tank")).thenExecute(() -> {
                left[0] = rig.tank(deep).share().getAmount();
                same(helper, TANK, left[0] + rig.tank(SOURCE).share().getAmount(), "mB in the two tanks");
                same(helper, 3_000, rig.tank(BESIDE).share().getAmount(), "mB in the station's own tank beside the clamp");
                rig.release(CLAMP);
            }).thenExecuteAfter(40, () -> {
                same(helper, left[0], rig.aboard(0, StrappedTankBlockEntity.class).share().getAmount(), "mB aboard two seconds after it left");
                same(helper, TANK - left[0], rig.tank(SOURCE).share().getAmount(), "mB the station has");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * To the drop: what the clamp says it gives is what it gives, and what the tanks lose. Each fluid is listed once, with all of it aboard, and
     * none goes in. Nothing comes out undocked, in the tick it docks, when stopped, or as it leaves. An Intake and a Helper Drone see no tank in it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void whatATurnedClampGivesIsWhatTheVesselLoses(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_992_000, 200, 3_000), near = new BlockPos(-1, 0, 3), lava = new BlockPos(1, 0, 4), far = new BlockPos(-1, 0, 6), dust = new BlockPos(1, 0, 7);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = station(1);
            station.put(CLAMP.above(), IntakeBlock.looking(ModBlocks.INTAKE.get().defaultBlockState(), Direction.UP, Direction.SOUTH));
            station.put(BESIDE, tank());
            BlockPos shown = CLAMP.east(2);
            station.put(shown, tank());
            List.of(shown.north(), shown.north().west()).forEach(at -> station.put(at, Blocks.STONE.defaultBlockState()));
            Rig rig = new Rig(helper, pos, station, row(0, 3, 8, Map.of(near, tank(), lava, tank(), far, tank(), dust, ModBlocks.DUST_TANK.get().defaultBlockState())));
            helper.startSequence().thenExecuteAfter(5, () -> {
                rig.clamp(CLAMP).setUnloads(true);
                gives(helper, rig.pipe(CLAMP), water(100), 0, "with nothing docked");
                rig.dock(CLAMP);
                rig.tank(near).handler().fill(water(3_000), FluidAction.EXECUTE);
                rig.tank(far).handler().fill(water(2_000), FluidAction.EXECUTE);
                rig.tank(lava).handler().fill(new FluidStack(Fluids.LAVA, 1_000), FluidAction.EXECUTE);
                same(helper, 500, rig.fluid(dust).fill(DustFluid.stack(DustKinds.ICE, 5), FluidAction.EXECUTE), "mB of dust put aboard");
                gives(helper, rig.pipe(CLAMP), water(100), 0, "in the tick it docked");
            }).thenWaitUntil(() -> assertGives(helper, rig.pipe(CLAMP))).thenExecute(() -> {
                IFluidHandler pipe = rig.pipe(CLAMP);
                List<String> listed = listed(pipe);
                helper.assertTrue(listed.size() == 3 && listed.contains("minecraft:water 5000") && listed.contains("minecraft:lava 1000") && listed.stream().anyMatch(line -> line.endsWith(" 500")),
                        "it lists " + listed);
                DockFillGameTests.takes(helper, pipe, water(1_000), 0, "turned round");
                helper.assertTrue(IntStream.range(0, 3).noneMatch(i -> pipe.isFluidValid(i, water(1))), "turned round, it says that water may go in");

                rig.tank(shown).handler().fill(water(1_234), FluidAction.EXECUTE);
                // Between the clamp, which a hologram there asks first, and the station's own tank.
                List<String> reads = ReadoutKinds.lines(ReadoutKinds.DEVICE.get(), rig.space, rig.at(CLAMP.east()), null);
                helper.assertTrue(reads.stream().anyMatch(line -> line.replaceAll("\\D", "").contains("1234")), "a hologram between the clamp and a tank reads " + reads);

                IntakeBlockEntity intake = (IntakeBlockEntity) rig.space.getBlockEntity(rig.at(CLAMP.above()));
                helper.assertTrue(!intake.hasTank(), "an Intake on the clamp takes it for a tank");
                HelperDrone drone = HelperDrone.spawn(rig.space, Vec3.atCenterOf(pos.above(4)), HelperLinks.EMPTY, null);
                String no = DroneJobs.ferry(rig.space, drone, rig.at(CLAMP), rig.at(BESIDE)).orElse("");
                drone.discard();
                helper.assertTrue(no.contains("at the source"), "a drone's ferry out of the clamp: " + no);

                gives(helper, pipe, water(4_000), 4_000, "of 5,000");
                helper.assertTrue(rig.tank(near).share().isEmpty() && rig.tank(far).share().getAmount() == 1_000, "it left " + rig.tank(near).share() + " and " + rig.tank(far).share());
                gives(helper, pipe, water(4_000), 1_000, "of the last 1,000");
                gives(helper, pipe, water(1), 0, "with no water left");
                FluidStack any = pipe.drain(300, FluidAction.SIMULATE);
                helper.assertTrue(any.is(Fluids.LAVA) && any.getAmount() == 300 && FluidStack.matches(any, pipe.drain(300, FluidAction.EXECUTE)), "asked for any fluid it gave " + any);
                same(helper, 700, rig.tank(lava).share().getAmount(), "mB of lava left aboard");
                gives(helper, pipe, DustFluid.stack(DustKinds.ICE, 9), 500, "of the dust");
                helper.assertTrue(listed(pipe).equals(List.of("minecraft:lava 700")), "in the end it lists " + listed(pipe));

                FluidStack some = new FluidStack(Fluids.LAVA, 100);
                rig.clamp(CLAMP).setFills(false);
                gives(helper, pipe, some, 0, "when stopped");
                helper.assertTrue(pipe.getTanks() == 0, "stopped, it lists " + listed(pipe));
                rig.clamp(CLAMP).setFills(true);
                gives(helper, pipe, some, 100, "when allowed again");
                rig.clamp(CLAMP).setUnloads(false);
                gives(helper, pipe, some, 0, "turned back");
                DockFillGameTests.takes(helper, pipe, some, 100, "turned back");
                rig.clamp(CLAMP).setUnloads(true);
                rig.release(CLAMP);
                gives(helper, pipe, some, 0, "in the tick it was let go");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * Tanks of several blocks, Create's, TFMG's and Create Propulsion's, each counted as the one it is: pulled at from the tick each vessel docks,
     * while they are in pieces, none loses a drop but what came out, and then all of it comes out, once.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    @SuppressWarnings("unchecked")
    public static void aTankOfSeveralBlocksIsEmptiedAsTheOneItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_993_000, 200, 3_000);
        List<String> kinds = List.of("create:fluid_tank", "tfmg:aluminum_fluid_tank", "tfmg:cast_iron_fluid_tank", "createpropulsion:platinum_fluid_tank", "createpropulsion:thruster");
        FluidStack diesel = DockFillGameTests.fluid("tfmg:diesel");
        TestAreas.inEntityTickingArea(helper, pos, 24, () -> {
            List<Block> blocks = kinds.stream().map(kind -> BuiltInRegistries.BLOCK.get(ResourceLocation.parse(kind))).toList();
            Rig rig = new Rig(helper, pos, station(kinds.size()));
            int[] had = new int[kinds.size()], out = new int[kinds.size()];
            List<Map<BlockPos, BlockState>> vessels = new ArrayList<>();
            for (int i = 0; i < kinds.size(); i++) {
                vessels.add(row(4 * i, 3, 4, cube(new BlockPos(4 * i, 0, 5), blocks.get(i).defaultBlockState())));
            }
            GameTestSequence steps = rig.vessels(helper.startSequence(), vessels.toArray(Map[]::new)).thenExecute(() -> {
                for (int i = 0; i < had.length; i++) {
                    Joined tank = new Joined(rig.space, rig.blocks(i, blocks.get(i)));
                    had[i] = tank.room() / 8 * 5;
                    tank.fill(helper, diesel.copyWithAmount(had[i]), tank.room());
                    rig.clamp(CLAMP.east(4 * i)).setUnloads(true);
                }
                IntStream.range(0, had.length).forEach(i -> rig.dock(CLAMP.east(4 * i)));
            });
            Runnable pull = () -> IntStream.range(0, had.length).forEach(i -> out[i] += rig.pipe(CLAMP.east(4 * i)).drain(diesel.copyWithAmount(10), FluidAction.EXECUTE).getAmount());
            DockFillGameTests.pushUntilWhole(steps, pull, () -> IntStream.range(0, had.length).forEach(i -> new Joined(rig.space, rig.at(new BlockPos(4 * i, 0, 5), 2)).assertWhole(helper)));
            steps.thenExecute(() -> {
                for (int i = 0; i < had.length; i++) {
                    IFluidHandler pipe = rig.pipe(CLAMP.east(4 * i));
                    helper.assertTrue(out[i] > 0, "nothing came out of the " + kinds.get(i));
                    gives(helper, pipe, diesel.copyWithAmount(Integer.MAX_VALUE), had[i] - out[i], "of the " + kinds.get(i) + ", which had " + had[i] + " and gave " + out[i]);
                    helper.assertTrue(pipe.getTanks() == 0, "the emptied " + kinds.get(i) + " is listed with " + listed(pipe));
                }
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A conduit on a turned clamp draws the vessel's battery into the station's: none is made or lost in any tick, the station's own battery beside
     * the clamp stays as it was, and what the vessel's Helm, Bunk, gyroscope and thruster have is left to them. Let go, it stops.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aCableAtATurnedClampEmptiesTheVesselsBatteriesAlone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_994_000, 200, 3_000), deep = new BlockPos(0, 0, 9), foot = new BlockPos(1, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = station(1);
            station.put(CABLE, DockChargeGameTests.conduit());
            station.put(STORE, DockChargeGameTests.battery());
            station.put(BESIDE, DockChargeGameTests.battery());
            BlockState bunk = ModBlocks.BUNK.get().defaultBlockState();
            BlockPos[] keep = {new BlockPos(1, 0, 3), new BlockPos(-1, 0, 4), new BlockPos(-1, 0, 6), foot};
            Rig rig = new Rig(helper, pos, station, row(0, 3, 8, Map.of(deep, DockChargeGameTests.battery(), keep[0], DockChargeGameTests.gyroscope(), keep[1], ModBlocks.HELM.get().defaultBlockState(),
                    keep[2], ModBlocks.ION_THRUSTER.get().defaultBlockState(), foot, bunk.setValue(BunkBlock.HEAD, false), foot.relative(BunkBlock.headSide(bunk)), bunk.setValue(BunkBlock.HEAD, true))));
            int start = 50_000;
            int[] had = new int[keep.length], left = new int[1];
            GameTestSequence steps = helper.startSequence().thenExecuteAfter(5, () -> {
                rig.clamp(CLAMP).setUnloads(true);
                DockChargeGameTests.shared(rig, BESIDE).changeStored(start);
                rig.dock(CLAMP);
                DockChargeGameTests.shared(rig, deep).changeStored(start);
                for (int i = 0; i < keep.length; i++) {
                    rig.space.getCapability(Capabilities.EnergyStorage.BLOCK, rig.at(keep[i]), null).receiveEnergy(1_000, false);
                    had[i] = DockChargeGameTests.stored(rig, keep[i]);
                    helper.assertTrue(had[i] > 0, "no power went into " + rig.space.getBlockState(rig.at(keep[i])));
                }
            }).thenWaitUntil(() -> helper.assertTrue(DockChargeGameTests.stored(rig, STORE) > 0, "no power reached the station's battery"));
            for (int tick = 0; tick < 60; tick++) {
                steps.thenExecuteAfter(1, () -> same(helper, start, DockChargeGameTests.sum(rig, deep, CABLE, STORE), "FE in the two batteries and the conduit"));
            }
            steps.thenWaitUntil(() -> helper.assertTrue(DockChargeGameTests.stored(rig, STORE) >= 5_000, "only " + DockChargeGameTests.stored(rig, STORE) + " FE reached the station's battery")).thenExecute(() -> {
                for (int i = 0; i < keep.length; i++) {
                    same(helper, had[i], DockChargeGameTests.stored(rig, keep[i]), "FE in " + rig.space.getBlockState(rig.at(keep[i])).getBlock());
                }
                same(helper, start, DockChargeGameTests.stored(rig, BESIDE), "FE in the station's own battery beside the clamp");
                left[0] = DockChargeGameTests.stored(rig, deep);
                rig.release(CLAMP);
            }).thenExecuteAfter(40, () -> {
                same(helper, left[0], rig.aboard(0, HullBatteryBlockEntity.class).storedEnergy(), "FE aboard two seconds after it left");
                same(helper, start - left[0], DockChargeGameTests.sum(rig, CABLE, STORE), "FE the station has");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * The hulls touch, so the station's conduit that draws at the clamp gives to a battery of the vessel too, and another is at the clamp's face:
     * power goes round, and in no tick is any made or lost. The vessel's own battery gives none through the face it is at.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void powerThatGoesRoundThroughATurnedClampIsNeverMade(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_995_000, 200, 3_000), store = new BlockPos(1, 0, 1), wire = new BlockPos(1, 0, 2), bow = new BlockPos(0, 0, 3), beside = new BlockPos(1, 0, 3), deep = new BlockPos(0, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            BlockState battery = DockChargeGameTests.battery();
            Map<BlockPos, BlockState> station = station(1);
            station.put(store, battery);
            station.put(wire, DockChargeGameTests.conduit());
            Rig rig = new Rig(helper, pos, station, row(0, 4, 5, Map.of(bow, battery, beside, battery, deep, battery)));
            BlockPos[] all = {store, wire, bow, beside, deep};
            int start = 20_000;
            GameTestSequence steps = helper.startSequence().thenExecuteAfter(5, () -> {
                rig.clamp(CLAMP).setUnloads(true);
                rig.dock(CLAMP);
                Stream.of(bow, beside, deep).forEach(at -> DockChargeGameTests.shared(rig, at).changeStored(start));
            }).thenWaitUntil(() -> {
                // The battery at the wire gives to it without the clamp too.
                helper.assertTrue(DockChargeGameTests.stored(rig, store) > 0, "no power reached the station's battery");
                helper.assertTrue(port(rig, CLAMP).extractEnergy(1, true) == 1, "the clamp gives no power yet");
            }).thenExecute(() -> {
                IEnergyStorage face = DockChargeGameTests.port(rig.space, rig.at(CLAMP), Direction.SOUTH);
                helper.assertTrue(!face.canExtract() && face.extractEnergy(100, true) == 0, "the clamp gives the vessel's own battery at its face power");
            });
            for (int tick = 0; tick < 100; tick++) {
                steps.thenExecuteAfter(1, () -> same(helper, 3 * start, DockChargeGameTests.sum(rig, all), "FE in the station and the vessel"));
            }
            steps.thenExecute(rig::remove).thenSucceed();
        });
    }

    /**
     * To the unit: what the clamp says it gives is what it gives, and what the batteries lose, down to the last. A battery of 2 by 2 by 2 blocks is
     * the one it is, also when pulled at while it comes apart as its vessel docks. Create Propulsion's joined ion thruster keeps its power.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aBatteryOfSeveralBlocksIsEmptiedAsTheOneItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_996_000, 200, 3_000), corner = new BlockPos(0, 0, 5), one = new BlockPos(4, 0, 5), two = new BlockPos(3, 0, 4), engine = new BlockPos(8, 0, 5);
        BlockPos second = CLAMP.east(4), third = CLAMP.east(8);
        TestAreas.inEntityTickingArea(helper, pos, 12, () -> {
            Block accumulator = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createaddition:modular_accumulator")), thruster = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createpropulsion:ion_thruster"));
            Rig rig = new Rig(helper, pos, station(3));
            int[] had = new int[1], out = new int[1];
            GameTestSequence steps = rig.vessels(helper.startSequence(), row(0, 3, 4, cube(corner, accumulator.defaultBlockState())),
                    row(4, 3, 6, Map.of(one, DockChargeGameTests.battery(), two, DockChargeGameTests.battery())), row(8, 3, 4, cube(engine, thruster.defaultBlockState()))).thenExecute(() -> {
                List<IEnergyStorage> whole = DockChargeGameTests.stores(rig.space, rig.blocks(0, accumulator));
                same(helper, 1, whole.size(), "batteries of 2 by 2 by 2 blocks before it docks");
                for (int push = 0; push < 20; push++) {
                    had[0] += whole.getFirst().receiveEnergy(Integer.MAX_VALUE, false);
                }
                helper.assertTrue(had[0] > 2_000, "the accumulator took " + had[0] + " FE");
                List.of(CLAMP, second, third).forEach(at -> {
                    rig.clamp(at).setUnloads(true);
                    rig.dock(at);
                });
                DockChargeGameTests.shared(rig, one).changeStored(2_500);
                DockChargeGameTests.shared(rig, two).changeStored(700);
            });
            DockFillGameTests.pushUntilWhole(steps, () -> out[0] += port(rig, CLAMP).extractEnergy(10, false), () -> {
                same(helper, 1, DockChargeGameTests.stores(rig.space, rig.at(corner, 2)).size(), "batteries of the eight blocks, once docked");
                same(helper, 1, DockChargeGameTests.controllers(rig, engine).size(), "thrusters of the eight blocks, once docked");
            });
            steps.thenWaitUntil(() -> helper.assertTrue(port(rig, second).extractEnergy(1, true) == 1, "the second clamp gives no power yet")).thenExecute(() -> {
                IEnergyStorage whole = DockChargeGameTests.stores(rig.space, rig.at(corner, 2)).getFirst();
                helper.assertTrue(out[0] > 0, "none came out as it was pulled at");
                same(helper, had[0] - out[0], whole.getEnergyStored(), "FE in the accumulator, of " + had[0] + " less the " + out[0] + " that came out");
                same(helper, whole.getEnergyStored(), port(rig, CLAMP).getEnergyStored(), "FE the clamp shows of the accumulator");
                same(helper, whole.getMaxEnergyStored(), port(rig, CLAMP).getMaxEnergyStored(), "FE of room the clamp shows of it");
                empties(helper, port(rig, CLAMP), List.of(whole), "the accumulator");
                IEnergyStorage port = port(rig, second);
                helper.assertTrue(port.canExtract() && !port.canReceive() && port.receiveEnergy(100, true) == 0 && port.receiveEnergy(100, false) == 0, "a turned clamp takes power too");
                same(helper, 1_700, port.extractEnergy(5_000, true), "FE it says two batteries give at once, one of them with 700");
                empties(helper, port, Stream.of(one, two).map(at -> rig.space.getCapability(Capabilities.EnergyStorage.BLOCK, rig.at(at), null)).toList(), "two batteries");

                IEnergyStorage engines = rig.space.getCapability(Capabilities.EnergyStorage.BLOCK, DockChargeGameTests.controllers(rig, engine).getFirst(), null);
                int fuel = engines.receiveEnergy(1_000, false);
                helper.assertTrue(fuel > 0 && engines.getEnergyStored() == fuel, "the thruster has " + engines.getEnergyStored() + " FE");
                same(helper, 0, port(rig, third).extractEnergy(1_000, false), "FE out of an ion thruster");
                same(helper, fuel, engines.getEnergyStored(), "FE the ion thruster keeps");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A Crafts &amp; Additions connector chooses to pull or to push once, as it is placed: placed on a turned clamp that holds nothing, it pulls, and
     * brings a vessel's power over its wire into the station's battery once one docks.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aConnectorPlacedAtATurnedClampDrawsTheNextVesselsPower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_001_000, 200, 3_000), aboard = new BlockPos(0, 0, 6), store = new BlockPos(-2, 0, 1), far = store.above();
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = station(1);
            station.put(store, DockChargeGameTests.battery());
            station.put(store.east(), Blocks.STONE.defaultBlockState());
            Rig rig = new Rig(helper, pos, station, row(0, 3, 5, Map.of(aboard, DockChargeGameTests.battery())));
            int start = 50_000;
            helper.startSequence().thenExecuteAfter(5, () -> {
                rig.clamp(CLAMP).setUnloads(true);
                BlockState near = connector(rig.space, rig.at(CLAMP));
                helper.assertTrue(near.getValue(AbstractConnectorBlock.MODE) == ConnectorMode.Pull, "placed on a turned clamp with nothing docked it is " + near);
                rig.space.setBlockAndUpdate(rig.at(CLAMP.above()), near);
                rig.space.setBlockAndUpdate(rig.at(far), connector(rig.space, rig.at(store)).setValue(AbstractConnectorBlock.MODE, ConnectorMode.Push));
                // As a wire spool does: each end's node 0 holds the other end.
                ((IWireNode) rig.space.getBlockEntity(rig.at(CLAMP.above()))).setNode(0, 0, rig.at(far), WireType.COPPER);
                ((IWireNode) rig.space.getBlockEntity(rig.at(far))).setNode(0, 0, rig.at(CLAMP.above()), WireType.COPPER);
                DockChargeGameTests.shared(rig.space, rig.aboard(0, HullBatteryBlockEntity.class).getBlockPos()).changeStored(start);
            }).thenExecuteAfter(20, () -> {
                same(helper, 0, DockChargeGameTests.stored(rig, store), "FE in the station's battery with nothing docked");
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> helper.assertTrue(DockChargeGameTests.stored(rig, store) >= 1_000, "only " + DockChargeGameTests.stored(rig, store) + " FE came over the wire, from " + rig.space.getBlockState(rig.at(CLAMP.above())) + ", where the clamp gives "
                    + port(rig, CLAMP).extractEnergy(100, true) + ", to " + rig.space.getBlockState(rig.at(far)))).thenExecute(() -> {
                int all = DockChargeGameTests.sum(rig, store, aboard);
                helper.assertTrue(all <= start && DockChargeGameTests.stored(rig, aboard) < start, "FE was made: " + all + " of " + start);
                rig.remove();
            }).thenSucceed();
        });
    }

    /** Turned round as a pump pushes and a battery gives at it: from that tick no more goes aboard, power comes back out, and not a drop or an FE is made or lost; turned back, both go aboard again. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aClampTurnedAsItFillsLosesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_002_000, 200, 3_000), tank = new BlockPos(0, 0, 6), battery = new BlockPos(1, 0, 4), wire = BESIDE, store = BESIDE.west();
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.pump(station(1));
            station.put(wire, DockChargeGameTests.conduit());
            station.put(store, DockChargeGameTests.battery());
            Rig rig = new Rig(helper, pos, station, row(0, 3, 5, Map.of(tank, tank(), battery, DockChargeGameTests.battery())));
            int start = 50_000;
            int[] fluid = new int[1], power = new int[1];
            Runnable whole = () -> {
                same(helper, TANK, rig.tank(SOURCE).share().getAmount() + rig.tank(tank).share().getAmount(), "mB in the two tanks");
                same(helper, start, DockChargeGameTests.sum(rig, store, wire, battery), "FE in the two batteries and the conduit");
            };
            GameTestSequence steps = rig.running(helper.startSequence(), water(TANK)).thenExecute(() -> {
                DockChargeGameTests.shared(rig, store).changeStored(start);
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> helper.assertTrue(rig.tank(tank).share().getAmount() >= 500 && DockChargeGameTests.stored(rig, battery) >= 2_000,
                    "aboard are only " + rig.tank(tank).share().getAmount() + " mB and " + DockChargeGameTests.stored(rig, battery) + " FE")).thenExecute(() -> {
                rig.clamp(CLAMP).setUnloads(true);
                fluid[0] = rig.tank(tank).share().getAmount();
                power[0] = DockChargeGameTests.stored(rig, battery);
            });
            for (int tick = 0; tick < 40; tick++) {
                steps.thenExecuteAfter(1, () -> {
                    whole.run();
                    helper.assertTrue(rig.tank(tank).share().getAmount() <= fluid[0] && DockChargeGameTests.stored(rig, battery) <= power[0],
                            "turned round, it went on filling: " + rig.tank(tank).share().getAmount() + " mB and " + DockChargeGameTests.stored(rig, battery) + " FE aboard, of " + fluid[0] + " and " + power[0]);
                });
            }
            steps.thenExecute(() -> {
                helper.assertTrue(DockChargeGameTests.stored(rig, battery) < power[0], "turned round, no power came out");
                fluid[0] = rig.tank(tank).share().getAmount();
                power[0] = DockChargeGameTests.stored(rig, battery);
                rig.clamp(CLAMP).setUnloads(false);
            }).thenWaitUntil(() -> helper.assertTrue(rig.tank(tank).share().getAmount() >= fluid[0] + 200 && DockChargeGameTests.stored(rig, battery) > power[0],
                    "turned back, it does not fill: " + rig.tank(tank).share().getAmount() + " mB and " + DockChargeGameTests.stored(rig, battery) + " FE aboard")).thenExecute(() -> {
                whole.run();
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A small connector as a player's click on the top of the block at {@code on} would place it. */
    private static BlockState connector(ServerLevel level, BlockPos on) {
        return CABlocks.SMALL_CONNECTOR.get().getStateForPlacement(new BlockPlaceContext(new UseOnContext(level, null, InteractionHand.MAIN_HAND, CABlocks.SMALL_CONNECTOR.asStack(),
                new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false))));
    }

    /** A vessel with a shuttle at its own clamp: turned round, the station's clamp empties the vessel and not the shuttle, whose blocks it holds too. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShipDockedToTheVesselIsNotEmptiedWithIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2_000_000, 200, 3_000), own = new BlockPos(0, 0, 4), ownPower = new BlockPos(1, 0, 4), second = new BlockPos(0, 0, 5), shuttles = new BlockPos(0, 0, 7), power = new BlockPos(1, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 3, Map.of(own, tank(), ownPower, DockChargeGameTests.battery(), second, clamp())),
                    row(0, 6, 6, Map.of(shuttles, tank(), power, DockChargeGameTests.battery())));
            helper.startSequence().thenExecuteAfter(5, () -> {
                Status status = rig.aboard(0, DockingClampBlockEntity.class).dock();
                helper.assertTrue(status == Status.DOCKED, "the shuttle did not dock to the vessel: " + status);
            }).thenExecuteAfter(10, () -> {
                rig.dock(CLAMP);
                rig.clamp(CLAMP).setUnloads(true);
                List.of(own, shuttles).forEach(at -> rig.tank(at).handler().fill(water(2_000), FluidAction.EXECUTE));
                List.of(ownPower, power).forEach(at -> DockChargeGameTests.shared(rig, at).changeStored(500));
            }).thenWaitUntil(() -> assertGives(helper, rig.pipe(CLAMP))).thenExecute(() -> {
                gives(helper, rig.pipe(CLAMP), water(TANK), 2_000, "with as much aboard its shuttle");
                same(helper, 2_000, rig.tank(shuttles).share().getAmount(), "mB aboard the shuttle");
                same(helper, 500, port(rig, CLAMP).extractEnergy(5_000, true), "FE it says it gives");
                same(helper, 500, port(rig, CLAMP).extractEnergy(5_000, false), "FE it gave");
                same(helper, 500, DockChargeGameTests.stored(rig, power), "FE aboard the shuttle");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * One way for a whole pad: turned at any cradle, all of it empties the parked ship, fluid and power, and a cradle that was turned as it stood
     * alone turns the pad it joins. A ship let go gives nothing though it is still over the pad.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aPadIsTurnedRoundAsOne(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_997_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            HangarRig rig = new HangarRig(helper, pos);
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.west(), tank());
            rig.space.setBlockAndUpdate(chest.east(), DockChargeGameTests.battery());
            ((StrappedTankBlockEntity) rig.space.getBlockEntity(chest.west())).handler().fill(water(4_000), FluidAction.EXECUTE);
            DockChargeGameTests.shared(rig.space, chest.east()).changeStored(900);
            BlockPos[] joins = new BlockPos[1];
            helper.startSequence().thenExecuteAfter(10, () -> {
                List<HangarCradleBlockEntity> cradles = rig.cradles();
                BlockPos any = cradles.get(1).getBlockPos();
                helper.assertTrue(connector(rig.space, any).getValue(AbstractConnectorBlock.MODE) == ConnectorMode.Push, "a connector placed at an empty pad that fills is on " + connector(rig.space, any));
                cradles.getLast().setUnloads(true);
                helper.assertTrue(cradles.stream().allMatch(HangarCradleBlockEntity::unloads), "turned at one cradle, another still fills");
                helper.assertTrue(connector(rig.space, any).getValue(AbstractConnectorBlock.MODE) == ConnectorMode.Pull, "a connector placed at an empty pad that is turned round is on " + connector(rig.space, any));
                cradles.getFirst().setUnloads(false);
                helper.assertTrue(cradles.stream().noneMatch(HangarCradleBlockEntity::unloads), "turned back at one cradle, another still unloads");
                // One turned round as it stood alone, and then the cradle between it and the pad.
                BlockPos first = cradles.getFirst().getBlockPos();
                joins[0] = first.west(2);
                List.of(first.west(2), first.west()).forEach(at -> rig.space.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState()));
                rig.space.setBlockAndUpdate(first.west(2), cradles.getFirst().getBlockState());
                ((HangarCradleBlockEntity) rig.space.getBlockEntity(first.west(2))).setUnloads(true);
                helper.assertTrue(!cradles.getFirst().unloads(), "a cradle that is not of the pad turned it");
                rig.space.setBlockAndUpdate(first.west(), cradles.getFirst().getBlockState());
            }).thenExecuteAfter(2 * HangarCradleBlockEntity.LOOK_TICKS, () -> List.of(joins[0], joins[0].east()).forEach(at -> rig.space.removeBlock(at, false)))
                    .thenExecuteAfter(2 * HangarCradleBlockEntity.LOOK_TICKS, () -> {
                helper.assertTrue(rig.cradles().stream().allMatch(HangarCradleBlockEntity::unloads), "a pad joined to a turned cradle was not turned with it");
                rig.put(1, 0, 0, 0, 0);
            }).thenWaitUntil(() -> rig.assertStatus(HangarRules.Status.PARKED)).thenWaitUntil(() -> assertGives(helper, pipe(rig.space, rig.cradle().getBlockPos()))).thenExecute(() -> {
                BlockPos last = rig.cradles().getLast().getBlockPos();
                gives(helper, pipe(rig.space, last), water(1_000), 1_000, "with a ship parked");
                same(helper, 900, DockChargeGameTests.port(rig.space, last, Direction.UP).extractEnergy(2_000, false), "FE it gave");
                helper.assertTrue(rig.cradle().filling().out() && rig.cradle().filling().state() == State.UNLOADING && rig.cradle().filling().stored() == 3_000
                        && rig.cradle().filling().power().state() == DockCharge.State.UNLOADING, "the pad reads " + rig.cradle().filling());
            }).thenExecuteAfter(20, () -> {
                // The goggles are worked out once a second.
                List<String> says = says(rig.cradle());
                helper.assertTrue(says.containsAll(List.of("dock_fill.out", "dock_fill.unloading")), "its goggles say " + says);
                rig.cradles().getFirst().setFills(false);
                gives(helper, pipe(rig.space, rig.cradles().getLast().getBlockPos()), water(100), 0, "when stopped at another cradle");
                rig.cradle().setFills(true);
                rig.cradle().release();
                gives(helper, pipe(rig.space, rig.cradle().getBlockPos()), water(100), 0, "as it leaves");
                for (String name : List.of(rig.shuttle, rig.carrier)) {
                    StationRigs.remove(rig.space.getServer(), rig.space, pos, name);
                }
            }).thenSucceed();
        });
    }

    /** A wrench at any of a Docking Collar's blocks turns it round, and it empties the vessel it holds at its box; the vessel's own collar stays as it was. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCollarIsTurnedByAWrenchAtAnyOfItsBlocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_998_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.UP);
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.above(), tank());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX(), pos.getY() + 4, pos.getZ());
            helper.startSequence().thenExecuteAfter(5, () -> {
                BlockPos main = rig.collar(rig.station).getBlockPos();
                List<BlockPos> parts = BlockPos.betweenClosedStream(main.offset(-2, -2, -2), main.offset(2, 2, 2)).map(BlockPos::immutable)
                        .filter(at -> rig.space.getBlockState(at).getBlock() instanceof DockingCollarBlock && DockingCollarBlock.at(rig.space, at) == rig.space.getBlockEntity(main)).toList();
                same(helper, 8, parts.size(), "blocks of the collar");
                boolean unloads = false;
                for (BlockPos part : parts) {
                    wrench(player, rig.space, part);
                    unloads = !unloads;
                    helper.assertTrue(rig.collar(rig.station).unloads() == unloads, "a wrench at " + part.subtract(main) + " from its box left it at " + !unloads);
                }
                rig.collar(rig.station).setUnloads(true);
                Status asked = rig.collar(rig.shuttle).dock();
                helper.assertTrue(asked == Status.DOCKED, "not docked: " + asked);
                BlockPos aboard = Ships.entitiesOf(rig.space, StationGameTests.shipNamed(rig.space, rig.station)).stream().filter(StrappedTankBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
                ((StrappedTankBlockEntity) rig.space.getBlockEntity(aboard)).handler().fill(water(1_000), FluidAction.EXECUTE);
            }).thenWaitUntil(() -> assertGives(helper, pipe(rig.space, rig.docked(true).getBlockPos()))).thenExecute(() -> {
                gives(helper, pipe(rig.space, rig.docked(false).getBlockPos()), water(1_000), 0, "at the vessel's own collar");
                gives(helper, pipe(rig.space, rig.docked(true).getBlockPos()), water(2_000), 1_000, "at the station's collar");
                TestPlayers.remove(player);
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * What the goggles, a client and a computer are told of a turned clamp; and that the way it is turned is saved, stays for the next vessel, and
     * is into the vessel in a save from before a holder could be turned.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aTurnedClampSaysSoAndStaysSoOverASave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_999_000, 200, 3_000), tank = new BlockPos(0, 0, 5), battery = new BlockPos(1, 0, 4);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 4, Map.of(tank, tank(), battery, DockChargeGameTests.battery())));
            DockingClampPeripheral lua = new DockingClampPeripheral();
            int[] ticks = new int[1];
            helper.startSequence().thenExecuteAfter(5, () -> {
                DockingClampBlockEntity clamp = rig.clamp(CLAMP);
                CompoundTag old = clamp.saveWithFullMetadata(rig.space.registryAccess());
                helper.assertTrue(!lua.isUnloading(clamp) && !says(clamp).contains("dock_fill.out"), "a fresh clamp is turned round: " + says(clamp));
                lua.setUnloading(clamp, true);
                helper.assertTrue(lua.isUnloading(clamp) && clamp.unloads() && says(clamp).contains("dock_fill.out"), "turned round with nothing docked, its goggles say " + says(clamp));
                helper.assertTrue(clamp.getUpdateTag(rig.space.registryAccess()).getBoolean("fill_out"), "a client is not told that it is turned round");
                CompoundTag turned = clamp.saveWithFullMetadata(rig.space.registryAccess());
                // Read into the clamp that stands there, as a chunk's load does into a new one.
                clamp.loadWithComponents(old, rig.space.registryAccess());
                helper.assertTrue(!clamp.unloads(), "a save from before it could be turned reads as turned round");
                clamp.loadWithComponents(turned, rig.space.registryAccess());
                helper.assertTrue(clamp.unloads(), "the way it was turned is not saved");
                rig.dock(CLAMP);
                rig.tank(tank).handler().fill(water(1_000), FluidAction.EXECUTE);
                DockChargeGameTests.shared(rig, battery).changeStored(1_000);
                reads(helper, rig, State.IDLE, DockCharge.State.IDLE);
            }).thenWaitUntil(() -> helper.assertTrue(ticks[0] == 40 || rig.pipe(CLAMP).drain(water(10), FluidAction.EXECUTE).getAmount() == 10 && port(rig, CLAMP).extractEnergy(10, false) == 10 && ++ticks[0] == 40,
                    ticks[0] + " pulls of 40")).thenExecute(() -> {
                reads(helper, rig, State.UNLOADING, DockCharge.State.UNLOADING);
                List<String> clamps = DockChargeGameTests.stores(rig, CLAMP), stones = DockChargeGameTests.stores(rig, CLAMP.south());
                helper.assertTrue(clamps.equals(stones), "a hologram reads of the clamp " + clamps + ", and of a stone " + stones);
                var reading = rig.clamp(CLAMP).filling();
                helper.assertTrue(reading.rate() > 150 && reading.rate() <= 200 && reading.power().rate() > 150 && reading.power().rate() <= 200, "10 a tick of each read as " + reading);
                Map<String, Object> told = lua.getFilling(rig.clamp(CLAMP));
                helper.assertTrue(told.equals(Map.of("state", "unloading", "name", "minecraft:water", "rate", reading.rate(), "amount", 600L, "capacity", (long) TANK,
                        "power", Map.of("state", "unloading", "rate", reading.power().rate(), "amount", 600L, "capacity", 100_000L))), "a computer reads " + told);
            }).thenExecuteAfter(20, () -> {
                // The goggles are worked out once a second.
                List<String> says = says(rig.clamp(CLAMP));
                helper.assertTrue(says.containsAll(List.of("dock_fill.out", "dock_fill.unloading", "dock_charge.unloading")), "its goggles say " + says);
                rig.pipe(CLAMP).drain(water(TANK), FluidAction.EXECUTE);
                port(rig, CLAMP).extractEnergy(TANK, false);
            }).thenExecuteAfter(60, () -> {
                reads(helper, rig, State.EMPTY, DockCharge.State.EMPTY);
                helper.assertTrue(rig.pipe(CLAMP).getTanks() == 0, "emptied, it lists " + listed(rig.pipe(CLAMP)));
                rig.clamp(CLAMP).setFills(false);
                reads(helper, rig, State.STOPPED, DockCharge.State.STOPPED);
                rig.release(CLAMP);
                helper.assertTrue(rig.clamp(CLAMP).unloads(), "it turned back as the vessel left");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A wrench turns a clamp and a cradle round and back; sneaking, or with another item, a player turns nothing and the block stays. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWrenchTurnsAHolderRoundAndASneakingOneDoesNot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_991_000, 80, 6_000);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            for (Block block : List.of(ModBlocks.DOCKING_CLAMP.get(), ModBlocks.HANGAR_CRADLE.get())) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(pos, block.defaultBlockState());
                DockHolder holder = (DockHolder) level.getBlockEntity(pos);
                wrench(player, level, pos);
                helper.assertTrue(holder.unloads(), "a wrench did not turn " + block);
                player.setShiftKeyDown(true);
                wrench(player, level, pos);
                player.setShiftKeyDown(false);
                helper.assertTrue(level.getBlockEntity(pos) == holder && holder.unloads(), "a sneaking wrench turned or took " + block);
                use(player, level, pos, new ItemStack(net.minecraft.world.item.Items.STICK));
                helper.assertTrue(holder.unloads(), "a stick turned " + block);
                wrench(player, level, pos);
                helper.assertTrue(!holder.unloads(), "a second wrench did not turn back " + block);
            }
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static void wrench(ServerPlayer player, ServerLevel level, BlockPos at) {
        use(player, level, at, AllItems.WRENCH.asStack());
    }

    /** {@code player} uses {@code stack} on the top of the block, through the server's own path for a click. */
    private static void use(ServerPlayer player, ServerLevel level, BlockPos at, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
    }

    /** What a cable over the clamp at {@code clamp} sees. */
    private static IEnergyStorage port(Rig rig, BlockPos clamp) {
        return DockChargeGameTests.port(rig.space, rig.at(clamp), Direction.UP);
    }

    /** Asked first and then done, {@code amount} each time, and of the fluid asked for. */
    private static void gives(GameTestHelper helper, IFluidHandler pipe, FluidStack asked, int amount, String when) {
        for (FluidAction action : List.of(FluidAction.SIMULATE, FluidAction.EXECUTE)) {
            FluidStack got = pipe.drain(asked, action);
            same(helper, amount, got.getAmount(), "mB it " + (action.simulate() ? "says it gives " : "gave ") + when);
            helper.assertTrue(got.isEmpty() || FluidStack.isSameFluidSameComponents(got, asked), "asked for " + asked + " it gives " + got);
        }
    }

    /** For a {@code thenWaitUntil}: fails until the vessel's tanks have settled after it was docked, and one of them has water. */
    private static void assertGives(GameTestHelper helper, IFluidHandler pipe) {
        helper.assertTrue(pipe.drain(water(1), FluidAction.SIMULATE).getAmount() == 1, "it gives no water yet");
    }

    private static List<String> listed(IFluidHandler pipe) {
        return IntStream.range(0, pipe.getTanks()).mapToObj(pipe::getFluidInTank).map(in -> BuiltInRegistries.FLUID.getKey(in.getFluid()) + " " + in.getAmount()).toList();
    }

    /** Takes all it gives, again and again, until {@code from} are empty: each time what it said, and what they lost. */
    private static void empties(GameTestHelper helper, IEnergyStorage port, List<IEnergyStorage> from, String what) {
        int before = from.stream().mapToInt(IEnergyStorage::getEnergyStored).sum();
        for (int pull = 0; pull < 10_000 && before > 0; pull++) {
            int says = port.extractEnergy(Integer.MAX_VALUE, true), took = port.extractEnergy(Integer.MAX_VALUE, false), after = from.stream().mapToInt(IEnergyStorage::getEnergyStored).sum();
            helper.assertTrue(took > 0 && says == took && after == before - took, what + " with " + before + " FE: the clamp said " + says + ", gave " + took + ", and " + after + " are left");
            before = after;
        }
        helper.assertTrue(before == 0 && port.extractEnergy(1, true) == 0, what + " has " + before + " FE in the end");
    }

    private static void reads(GameTestHelper helper, Rig rig, State state, DockCharge.State power) {
        var reading = rig.clamp(CLAMP).filling();
        helper.assertTrue(reading != null && reading.out() && reading.state() == state && reading.power().state() == power, "it reads " + reading + ", not " + state + " and " + power);
    }
}
