package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.hull.StrappedTankBlockEntity;
import com.voidreclaimer.machine.ElectrolyzerBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockFill.State;
import com.voidreclaimer.station.DockingClampBlock;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import com.voidreclaimer.station.HangarCradleBlockEntity;
import com.voidreclaimer.station.HangarRules;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A pipe at a Docking Clamp, a Docking Collar or a Hangar Cradle fills the tanks of the vessel it holds ({@code station/DockFill}): only that
 * vessel's, no more than they have room for, and never the other way.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class DockFillGameTests {
    /** What one block of a Strapped Fuel Tank and one Chemical Thruster hold, by the config's defaults. */
    private static final int TANK = 8_000, THRUSTER = 4_000;

    // Places from the station's Anchor; a clamp's face, and so the seam, is between z 2 and z 3. The second clamp is 4 to the side.
    private static final BlockPos CLAMP = new BlockPos(0, 0, 2), CLAMP_2 = new BlockPos(4, 0, 2);
    /** Touches the clamp and is the station's own. */
    private static final BlockPos BESIDE = new BlockPos(-1, 0, 2);
    private static final BlockPos PIPE = new BlockPos(0, 1, 2), PUMP = new BlockPos(0, 2, 2), SOURCE = new BlockPos(0, 3, 2);
    private static final BlockPos COG = new BlockPos(1, 2, 2), MOTOR = new BlockPos(1, 1, 2);

    private DockFillGameTests() {}

    /**
     * A pump over the clamp pushes down a pipe into it. With nothing docked not a drop leaves the station; docked, a tank six blocks behind the
     * bow fills and the station's own beside the clamp stays empty; let go under the running pump, the flow stops and every drop is in one of
     * the two.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPumpAtTheClampFillsATankDeepAboardAndNotTheStationsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_944_000, 200, 3_000), deep = new BlockPos(0, 0, 9);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Map<BlockPos, BlockState> station = pump(station(1));
            station.put(BESIDE, tank());
            Rig rig = new Rig(helper, pos, station, row(0, 3, 8, Map.of(deep, tank())));
            int[] left = new int[1];
            rig.running(helper.startSequence(), water(TANK))
                    .thenExecuteAfter(60, () -> {
                        same(helper, TANK, rig.tank(SOURCE).share().getAmount(), "mB in the station's tank with nothing docked");
                        rig.dock(CLAMP);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(rig.tank(deep).share().getAmount() >= 1_000, "only " + rig.tank(deep).share().getAmount() + " mB reached the vessel's tank"))
                    .thenExecute(() -> {
                        left[0] = rig.tank(deep).share().getAmount();
                        same(helper, TANK, left[0] + rig.tank(SOURCE).share().getAmount(), "mB in the two tanks");
                        same(helper, 0, rig.tank(BESIDE).share().getAmount(), "mB in the station's own tank beside the clamp");
                        rig.release(CLAMP);
                    })
                    .thenExecuteAfter(40, () -> {
                        same(helper, left[0], rig.aboard(0, StrappedTankBlockEntity.class).share().getAmount(), "mB aboard two seconds after it left");
                        same(helper, TANK - left[0], rig.tank(SOURCE).share().getAmount(), "mB the station kept");
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /** To the drop: what a push would do is what it does, up to full, and neither undocked nor as it leaves is any taken. Nothing comes out. The next vessel is filled by its own tanks. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theClampTakesWhatTheVesselHasRoomForAndGivesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_945_000, 200, 3_000), tank = new BlockPos(0, 0, 6), others = new BlockPos(1, 0, 4);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 5, Map.of(tank, tank())));
            helper.startSequence().thenExecuteAfter(5, () -> {
                IFluidHandler pipe = rig.pipe(CLAMP);
                takes(helper, pipe, water(500), 0, "with nothing docked");
                rig.dock(CLAMP);
                takes(helper, pipe, water(1_000), 0, "in the tick it docked");
            }).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                IFluidHandler pipe = rig.pipe(CLAMP);
                same(helper, 1_000, pipe.fill(water(1_000), FluidAction.SIMULATE), "mB it would take");
                same(helper, 0, rig.tank(tank).share().getAmount(), "mB aboard after only asking");
                takes(helper, pipe, water(1_000), 1_000, "into an empty tank");
                same(helper, 1_000, rig.tank(tank).share().getAmount(), "mB aboard");
                takes(helper, pipe, new FluidStack(Fluids.LAVA, 1_000), 0, "of another fluid than its one tank holds");
                helper.assertTrue(pipe.drain(1_000, FluidAction.EXECUTE).isEmpty() && pipe.drain(water(1_000), FluidAction.EXECUTE).isEmpty() && pipe.getTanks() == 0,
                        "fluid came out through the clamp");
                takes(helper, pipe, water(TANK), TANK - 1_000, "with 1000 mB aboard");
                takes(helper, pipe, water(1), 0, "when full");
                same(helper, TANK, rig.tank(tank).share().getAmount(), "mB aboard, full");
                rig.tank(tank).handler().drain(3_000, FluidAction.EXECUTE);
                rig.release(CLAMP);
                takes(helper, pipe, water(1_000), 0, "in the tick it was let go");
                same(helper, TANK - 3_000, rig.aboard(0, StrappedTankBlockEntity.class).share().getAmount(), "mB it left with");
            }).thenExecuteAfter(10, () -> {
                takes(helper, rig.pipe(CLAMP), water(1_000), 0, "once it is away");
                rig.removeVessel(0);
            }).thenExecuteAfter(10, () -> rig.vessel(row(0, 3, 4, Map.of(others, tank())))).thenExecuteAfter(5, () -> {
                rig.dock(CLAMP);
                takes(helper, rig.pipe(CLAMP), water(300), 0, "in the tick the next vessel docked");
            }).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                takes(helper, rig.pipe(CLAMP), water(300), 300, "from the next vessel, its tank in another place");
                same(helper, 300, rig.tank(others).share().getAmount(), "mB aboard the next vessel");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** Two clamps of one station, a vessel at each: a push at one goes to its own vessel, and to none when that one is full. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void eachOfTwoClampsFillsItsOwnVessel(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_946_000, 200, 3_000), one = new BlockPos(0, 0, 5), two = new BlockPos(4, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            BlockState lengthwise = tank().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
            Rig rig = new Rig(helper, pos, station(2), row(0, 3, 4, Map.of(one, tank())), row(4, 3, 4, Map.of(two, lengthwise, two.south(), lengthwise)));
            helper.startSequence().thenExecuteAfter(5, () -> {
                rig.dock(CLAMP);
                takes(helper, rig.pipe(CLAMP_2), water(100), 0, "at the clamp that holds nothing");
                rig.dock(CLAMP_2);
            }).thenWaitUntil(() -> {
                rig.assertFills(CLAMP);
                rig.assertFills(CLAMP_2);
            }).thenExecute(() -> {
                takes(helper, rig.pipe(CLAMP), water(700), 700, "at the first clamp");
                takes(helper, rig.pipe(CLAMP_2), water(300), 300, "at the second clamp");
                same(helper, 700, rig.tank(one).share().getAmount(), "mB aboard the first vessel");
                same(helper, 300, rig.tank(two).row().total(), "mB aboard the second vessel");
                takes(helper, rig.pipe(CLAMP), water(2 * TANK), TANK - 700, "at the first clamp, more than its vessel has room for");
                same(helper, 300, rig.tank(two).row().total(), "mB aboard the second vessel after the first was filled");
                // Its tank is two blocks long, each with a way in of its own: it has the room of two, not of four.
                takes(helper, rig.pipe(CLAMP_2), water(5 * TANK), 2 * TANK - 300, "at the second clamp, more than its one long tank has room for");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A vessel comes in with a shuttle at its own clamp: the station's fills the vessel and not the shuttle, whose blocks it holds too. The
     * vessel's own clamp fills the shuttle, until the vessel is cast off: in that tick it takes nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipDockedToTheVesselIsNotFilledWithIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_947_000, 200, 3_000), own = new BlockPos(0, 0, 4), shuttles = new BlockPos(0, 0, 7), second = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 3, Map.of(own, tank(), second, clamp())), row(0, 6, 6, Map.of(shuttles, tank())));
            helper.startSequence().thenExecuteAfter(5, () -> {
                Status status = rig.aboard(0, DockingClampBlockEntity.class).dock();
                helper.assertTrue(status == Status.DOCKED, "the shuttle did not dock to the vessel: " + status);
            }).thenWaitUntil(() -> assertFills(helper, pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos()))).thenExecute(() -> {
                // The clamp knows now where the shuttle's tank is, which moves as the vessel docks.
                takes(helper, pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos()), water(50), 50, "at the vessel's own clamp before it docks");
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> {
                rig.assertFills(CLAMP);
                rig.assertFills(second);
            }).thenExecute(() -> {
                takes(helper, rig.pipe(CLAMP), water(2 * TANK), TANK, "with a tank aboard the vessel and one aboard its shuttle");
                same(helper, TANK, rig.tank(own).share().getAmount(), "mB aboard the vessel");
                same(helper, 0, rig.tank(shuttles).share().getAmount() - 50, "mB more aboard its shuttle");
                IFluidHandler inner = rig.pipe(second);
                takes(helper, inner, water(200), 200, "at the vessel's own clamp");
                same(helper, 250, rig.tank(shuttles).share().getAmount(), "mB aboard the shuttle by the vessel's own clamp");
                rig.space.removeBlock(rig.at(CLAMP), false);
                takes(helper, inner, water(200), 0, "at the vessel's own clamp as the vessel is cast off");
            }).thenExecuteAfter(10, () -> {
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * Dust goes to a Dust Tank before a fuel tank that is nearer. A fuel goes first where there is some of it, then to the nearest tank or engine
     * that takes it. A tank in use as a boiler gets no water, and a Basin, which would hold some, is no tank.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theTanksAreFilledInOrderAndABoilerIsNotATank(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_948_000, 200, 3_000);
        BlockPos near = new BlockPos(-1, 0, 3), engine = new BlockPos(1, 0, 5), far = new BlockPos(-1, 0, 7), dust = new BlockPos(1, 0, 8), boiler = new BlockPos(0, 1, 6);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 8, Map.of(near, tank(), engine, ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState(), far, tank(),
                    dust, ModBlocks.DUST_TANK.get().defaultBlockState(), boiler, AllBlocks.FLUID_TANK.getDefaultState(),
                    boiler.south(), AllBlocks.BASIN.getDefaultState())));
            Fluid fuel = BuiltInRegistries.FLUID.get(VoidReclaimer.id("nebulite_propellant"));
            helper.startSequence().thenExecuteAfter(5, () -> {
                rig.dock(CLAMP);
            }).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                // Set by the tank that stands there: an engine tells its tank as it is placed.
                rig.space.setBlockAndUpdate(rig.at(boiler).west(), AllBlocks.STEAM_ENGINE.getDefaultState().setValue(SteamEngineBlock.FACE, AttachFace.WALL)
                        .setValue(SteamEngineBlock.FACING, Direction.WEST));
            }).thenWaitUntil(() -> {
                helper.assertTrue(rig.fluid(boiler) instanceof BoilerData.BoilerFluidHandler, "the tank with an engine on it is no boiler: " + rig.fluid(boiler));
            }).thenExecute(() -> {
                IFluidHandler pipe = rig.pipe(CLAMP);
                takes(helper, pipe, new FluidStack(Fluids.LAVA, 100), 100, "of lava, with every tank empty");
                same(helper, 100, rig.tank(near).handler().drain(TANK, FluidAction.EXECUTE).getAmount(), "mB of lava in the nearest tank");
                takes(helper, pipe, DustFluid.stack(DustKinds.ICE, 5), 500, "of dust");
                float held = ((DustTankBlockEntity) rig.space.getBlockEntity(rig.at(dust))).held().get(DustKinds.ICE);
                helper.assertTrue(held == 5, held + " dust in the Dust Tank, not 5");
                same(helper, 10, rig.tank(far).handler().fill(new FluidStack(fuel, 10), FluidAction.EXECUTE), "mB put in the far tank");
                takes(helper, pipe, new FluidStack(fuel, TANK), TANK, "of fuel");
                same(helper, TANK, rig.tank(far).share().getAmount(), "mB in the far tank, which had some");
                same(helper, 10, rig.tank(near).share().getAmount(), "mB in the near tank, which had none");
                takes(helper, pipe, new FluidStack(fuel, 3 * TANK), TANK - 10 + THRUSTER, "of fuel, more than there is room for");
                same(helper, THRUSTER, rig.fluid(engine).getFluidInTank(0).getAmount(), "mB in the engine");
                // Every tank of the vessel is full now: only the boiler would swallow water.
                takes(helper, rig.pipe(CLAMP), water(1_000), 0, "of water, with only a boiler and a Basin to take it");
                rig.space.removeBlock(rig.at(boiler).west(), false);
            }).thenExecuteAfter(25, () -> {
                takes(helper, rig.pipe(CLAMP), water(20_000), TANK, "of water, with the engine gone from the tank");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** What the goggles and a computer read as it fills, and the computer's stop: kept over a save, and off in one from before there was a stop. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void theClampSaysWhatGoesAcrossAndAComputersStopIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_949_000, 200, 3_000), tank = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 4, Map.of(tank, tank())));
            int[] ticks = new int[1];
            CompoundTag[] kept = new CompoundTag[1];
            helper.startSequence().thenExecuteAfter(5, () -> {
                helper.assertTrue(rig.clamp(CLAMP).filling() == null && says(rig.clamp(CLAMP)).stream().noneMatch(line -> line.startsWith("dock_fill")),
                        "with nothing docked it speaks of filling: " + says(rig.clamp(CLAMP)));
                rig.dock(CLAMP);
                reads(helper, rig, State.IDLE, 0, 0);
            }).thenWaitUntil(() -> {
                // 40 ticks of 10 mB each.
                helper.assertTrue(ticks[0] == 40 || rig.pipe(CLAMP).fill(water(10), FluidAction.EXECUTE) == 10 && ++ticks[0] == 40, ticks[0] + " pushes of 40");
            }).thenExecute(() -> {
                reads(helper, rig, State.FILLING, 400, TANK);
                int rate = rig.clamp(CLAMP).filling().rate();
                helper.assertTrue(rate > 150 && rate <= 200, "10 mB a tick read as " + rate + " mB a second");
                Map<String, Object> lua = new com.voidreclaimer.compat.cc.DockingClampPeripheral().getFilling(rig.clamp(CLAMP));
                helper.assertTrue(lua.equals(Map.of("state", "filling", "name", "minecraft:water", "rate", rate, "amount", 400L, "capacity", (long) TANK)), "a computer reads " + lua);
                rig.pipe(CLAMP).fill(water(TANK), FluidAction.EXECUTE);
            }).thenExecuteAfter(1, () -> {
                rig.pipe(CLAMP).fill(water(10), FluidAction.SIMULATE);
                reads(helper, rig, State.FULL, TANK, TANK);
            }).thenExecuteAfter(60, () -> {
                reads(helper, rig, State.IDLE, TANK, TANK);
                rig.pipe(CLAMP).fill(new FluidStack(Fluids.LAVA, 10), FluidAction.SIMULATE);
                reads(helper, rig, State.NO_TANK, 0, 0);
                rig.tank(tank).handler().drain(1_000, FluidAction.EXECUTE);
                DockingClampBlockEntity clamp = rig.clamp(CLAMP);
                CompoundTag before = clamp.saveWithFullMetadata(rig.space.registryAccess());
                clamp.setFills(false);
                takes(helper, rig.pipe(CLAMP), water(100), 0, "when stopped");
                helper.assertTrue(clamp.filling().state() == State.STOPPED && says(clamp).contains("dock_fill.stopped"), "stopped, it says " + says(clamp));
                CompoundTag after = clamp.saveWithFullMetadata(rig.space.registryAccess());
                // Read into the clamp that stands there, as a chunk's load does into a new one.
                clamp.loadWithComponents(before, rig.space.registryAccess());
                helper.assertTrue(clamp.fills(), "a save from before the stop reads as stopped");
                kept[0] = after;
            }).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                DockingClampBlockEntity clamp = rig.clamp(CLAMP);
                takes(helper, rig.pipe(CLAMP), water(100), 100, "by a save from before the stop");
                clamp.loadWithComponents(kept[0], rig.space.registryAccess());
                takes(helper, rig.pipe(CLAMP), water(100), 0, "stopped, over a save");
                clamp.setFills(true);
            }).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                DockingClampBlockEntity clamp = rig.clamp(CLAMP);
                takes(helper, rig.pipe(CLAMP), water(100), 100, "when allowed again");
                clamp.setFills(false);
                rig.release(CLAMP);
                helper.assertTrue(!clamp.fills(), "the stop went with the vessel");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A hangar pad fills the ship parked on it from any of its cradles, all of them one way in: Create adds up the ends of a pipe by that. A stop
     * at one cradle stops the pad, and a ship let go gets nothing though it is still over the pad.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void anyCradleOfAPadFillsTheParkedShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_950_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            HangarRig rig = new HangarRig(helper, pos);
            List<BlockCapabilityCache<IFluidHandler, Direction>> kept = new ArrayList<>();
            List<BlockPos> joined = new ArrayList<>();
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.west(), tank());
            helper.startSequence().thenExecuteAfter(10, () -> {
                takes(helper, pipe(rig.space, rig.cradle().getBlockPos()), water(100), 0, "with nothing parked");
                // Another first cell joins the pad, and beside it one that a computer had stopped while it stood alone; then both go again.
                List<HangarCradleBlockEntity> cradles = rig.cradles();
                BlockPos first = cradles.getFirst().getBlockPos();
                joined.addAll(List.of(first.west(2), first.west()));
                kept.add(BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, rig.space, cradles.getLast().getBlockPos(), Direction.UP));
                kept.getFirst().getCapability();
                joined.reversed().forEach(at -> rig.space.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState()));
                rig.space.setBlockAndUpdate(joined.getFirst(), cradles.getFirst().getBlockState());
                ((HangarCradleBlockEntity) rig.space.getBlockEntity(joined.getFirst())).setFills(false);
                helper.assertTrue(cradles.getFirst().fills(), "a cradle that is not of the pad stopped it");
                rig.space.setBlockAndUpdate(joined.getLast(), cradles.getFirst().getBlockState());
            }).thenWaitUntil(() -> helper.assertTrue(kept.getFirst().getCapability() == ((HangarCradleBlockEntity) rig.space.getBlockEntity(joined.getFirst())).fluids(),
                    "a pipe has another way in than that of the cradle that joined the pad as its first")).thenExecute(() -> {
                joined.forEach(at -> rig.space.removeBlock(at, false));
            }).thenExecuteAfter(2 * HangarCradleBlockEntity.LOOK_TICKS, () -> {
                HangarCradleBlockEntity first = rig.cradles().getFirst();
                helper.assertTrue(kept.getFirst().getCapability() == first.fluids(), "a pipe still has the way in of the cradle that came and went");
                helper.assertTrue(!first.fills(), "a pad joined to a stopped cradle was not stopped with it");
                first.setFills(true);
                rig.put(1, 0, 0, 0, 0);
            }).thenWaitUntil(() -> rig.assertStatus(HangarRules.Status.PARKED)).thenWaitUntil(() -> assertFills(helper, pipe(rig.space, rig.cradle().getBlockPos()))).thenExecuteAfter(HangarCradleBlockEntity.LOOK_TICKS, () -> {
                List<HangarCradleBlockEntity> cradles = rig.cradles();
                IFluidHandler pipe = pipe(rig.space, cradles.getLast().getBlockPos());
                helper.assertTrue(cradles.stream().allMatch(cradle -> pipe(rig.space, cradle.getBlockPos()) == pipe), "the pad's cradles are not one way in");
                helper.assertTrue(kept.removeFirst().getCapability() == pipe, "the pipe that was there all along has another way in");
                takes(helper, pipe, water(1_000), 1_000, "with a ship parked");
                StrappedTankBlockEntity tank = Ships.entitiesOf(rig.space, rig.ship(rig.carrier)).stream().filter(StrappedTankBlockEntity.class::isInstance)
                        .map(StrappedTankBlockEntity.class::cast).findFirst().orElseThrow();
                same(helper, 1_000, tank.share().getAmount(), "mB aboard the parked ship");
                helper.assertTrue(rig.cradle().filling().state() == State.FILLING && rig.cradle().filling().stored() == 1_000, "the pad reads " + rig.cradle().filling());
            }).thenExecuteAfter(20, () -> {
                // The goggles are worked out once a second.
                helper.assertTrue(says(rig.cradle()).contains("dock_fill.filling"), "its goggles say " + says(rig.cradle()));
                List<HangarCradleBlockEntity> cradles = rig.cradles();
                IFluidHandler pipe = pipe(rig.space, cradles.getLast().getBlockPos());
                cradles.getFirst().setFills(false);
                helper.assertTrue(cradles.stream().noneMatch(HangarCradleBlockEntity::fills), "stopped at one cradle, another still fills");
                takes(helper, pipe, water(100), 0, "when stopped");
                cradles.getLast().setFills(true);
                takes(helper, pipe, water(100), 100, "when allowed again");
                HangarRules.Status went = rig.cradle().release();
                helper.assertTrue(went == HangarRules.Status.LEAVING, "it was not let go: " + went);
                takes(helper, pipe, water(100), 0, "as it leaves");
            }).thenExecuteAfter(5, () -> {
                rig.assertStatus(HangarRules.Status.LEAVING);
                takes(helper, pipe(rig.space, rig.cradle().getBlockPos()), water(100), 0, "over the pad, leaving");
                // The pad loses its first row, and with it the cell whose way in all the others gave: a pipe that kept it asks again.
                List<HangarCradleBlockEntity> cradles = rig.cradles();
                kept.add(BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, rig.space, cradles.getLast().getBlockPos(), Direction.UP));
                helper.assertTrue(kept.getFirst().getCapability() == cradles.getFirst().fluids(), "a pipe keeps another way in than the pad's");
                cradles.stream().filter(cradle -> cradle.getBlockPos().getX() == cradles.getFirst().getBlockPos().getX()).forEach(cradle -> rig.space.removeBlock(cradle.getBlockPos(), false));
            }).thenExecuteAfter(2 * HangarCradleBlockEntity.LOOK_TICKS, () -> {
                helper.assertTrue(kept.getFirst().getCapability() == rig.cradles().getFirst().fluids(), "a pipe still has the way in of a cradle that is gone");
                for (String name : List.of(rig.shuttle, rig.carrier)) {
                    StationRigs.remove(rig.space.getServer(), rig.space, pos, name);
                }
            }).thenSucceed();
        });
    }

    /** A Docking Collar fills the vessel it holds, at the piece with the brass box. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCollarFillsTheVesselAtItsBox(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_952_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 12, () -> {
            CollarRig rig = new CollarRig(helper, pos, Direction.NORTH, Direction.UP);
            BlockPos chest = Ships.entitiesOf(rig.space, rig.ship(rig.shuttle)).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow().getBlockPos();
            rig.space.setBlockAndUpdate(chest.above(), tank());
            helper.startSequence().thenExecuteAfter(5, () -> {
                Status asked = rig.collar(rig.shuttle).dock();
                helper.assertTrue(asked == Status.DOCKED, "not docked: " + asked);
            }).thenWaitUntil(() -> assertFills(helper, pipe(rig.space, rig.docked(true).getBlockPos()))).thenExecute(() -> {
                takes(helper, pipe(rig.space, rig.docked(true).getBlockPos()), water(1_000), 1_000, "at the station's collar");
                takes(helper, pipe(rig.space, rig.docked(false).getBlockPos()), water(1_000), 0, "at the vessel's own collar");
                rig.docked(true).release();
                takes(helper, pipe(rig.space, rig.collar(rig.station).getBlockPos()), water(1_000), 0, "at the station's collar once let go");
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A tank of 2 by 2 by 2 blocks aboard comes apart as its vessel docks and joins a moment later. A pump that has pushed lava at the clamp all
     * the while puts none into its empty pieces, which would pour the vessel's water away as they join.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPumpAlreadyPushingAtTheClampSpoilsNoTankThatIsStillInPieces(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_951_000, 200, 3_000), corner = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, pump(station(1)));
            FluidStack lava = new FluidStack(Fluids.LAVA, TANK);
            rig.vessels(rig.running(helper.startSequence(), lava), row(0, 3, 4, cube(corner, AllBlocks.FLUID_TANK.getDefaultState())))
                    .thenExecuteAfter(60, () -> {
                        same(helper, TANK, rig.tank(SOURCE).share().getAmount(), "mB of lava in the station's tank with nothing docked");
                        new Joined(rig.space, rig.blocks(0, AllBlocks.FLUID_TANK.get())).fill(helper, water(40_000), 8 * TANK);
                        rig.dock(CLAMP);
                    })
                    .thenExecuteAfter(60, () -> {
                        new Joined(rig.space, rig.at(corner, 2)).holds(helper, water(40_000), lava, 8 * TANK);
                        same(helper, TANK, rig.tank(SOURCE).share().getAmount(), "mB of lava the station kept");
                        takes(helper, rig.pipe(CLAMP), water(100), 100, "once the tank is whole");
                        rig.remove();
                    })
                    .thenSucceed();
        });
    }

    /**
     * The same of every kind of tank that joins, TFMG's and Create Propulsion's too, with another fluid pushed at each clamp at every tick from
     * the one it docks in. TFMG's steel tank is not here: it spills some by itself whenever its ship docks or leaves
     * (known issue tank-spills-as-it-moves).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    @SuppressWarnings("unchecked")
    public static void noKindOfJoinedTankLosesFluidToAPushAsItDocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_953_000, 200, 3_000);
        List<String> kinds = List.of("tfmg:aluminum_fluid_tank", "tfmg:cast_iron_fluid_tank", "createpropulsion:platinum_fluid_tank", "createpropulsion:platinum_fluid_vessel", "createpropulsion:thruster");
        FluidStack diesel = fluid("tfmg:diesel"), gasoline = fluid("tfmg:gasoline");
        TestAreas.inEntityTickingArea(helper, pos, 24, () -> {
            List<Block> blocks = kinds.stream().map(kind -> BuiltInRegistries.BLOCK.get(ResourceLocation.parse(kind))).toList();
            Rig rig = new Rig(helper, pos, station(kinds.size()));
            int[] room = new int[kinds.size()];
            List<Map<BlockPos, BlockState>> vessels = new ArrayList<>();
            for (int i = 0; i < kinds.size(); i++) {
                helper.assertTrue(blocks.get(i) != Blocks.AIR, "there is no " + kinds.get(i));
                vessels.add(row(4 * i, 3, 4, cube(new BlockPos(4 * i, 0, 5), blocks.get(i).defaultBlockState())));
            }
            GameTestSequence steps = rig.vessels(helper.startSequence(), vessels.toArray(Map[]::new))
                    .thenExecute(() -> {
                        for (int i = 0; i < room.length; i++) {
                            Joined tank = new Joined(rig.space, rig.blocks(i, blocks.get(i)));
                            room[i] = tank.room();
                            tank.fill(helper, diesel.copyWithAmount(room[i] / 8 * 5), room[i]);
                        }
                        IntStream.range(0, room.length).forEach(i -> rig.dock(CLAMP.east(4 * i)));
                    });
            Runnable push = () -> IntStream.range(0, room.length).forEach(i -> rig.pipe(CLAMP.east(4 * i)).fill(gasoline, FluidAction.EXECUTE));
            pushUntilWhole(steps, push, () -> IntStream.range(0, room.length).forEach(i -> new Joined(rig.space, rig.at(new BlockPos(4 * i, 0, 5), 2)).assertWhole(helper)));
            steps.thenExecute(() -> {
                for (int i = 0; i < room.length; i++) {
                    new Joined(rig.space, rig.at(new BlockPos(4 * i, 0, 5), 2)).holds(helper, diesel.copyWithAmount(room[i] / 8 * 5), gasoline, room[i]);
                    takes(helper, rig.pipe(CLAMP.east(4 * i)), diesel.copyWithAmount(100), 100, "by the " + kinds.get(i) + " once it is whole");
                }
                rig.remove();
            }).thenSucceed();
        });
    }

    /** The holder moves too, with the tank it fills: a freighter with a shuttle at its own clamp docks, and that clamp is pushed at all the while. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aClampMovedWithItsVesselWaitsForTheTankAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_954_000, 200, 3_000), second = new BlockPos(0, 0, 5), corner = new BlockPos(0, 0, 8);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            // The tank lies in one chunk of the station's plot: over a border Create spills some of it by itself (known issue tank-spills-as-it-moves).
            Rig rig = new Rig(helper, pos, station(1));
            FluidStack lava = new FluidStack(Fluids.LAVA, 1_000);
            GameTestSequence steps = rig.vessels(helper.startSequence(), row(0, 3, 4, Map.of(second, clamp())), row(0, 6, 7, cube(corner, AllBlocks.FLUID_TANK.getDefaultState())))
                    .thenExecute(() -> {
                        new Joined(rig.space, rig.blocks(1, AllBlocks.FLUID_TANK.get())).fill(helper, water(40_000), 8 * TANK);
                        Status status = rig.aboard(0, DockingClampBlockEntity.class).dock();
                        helper.assertTrue(status == Status.DOCKED, "the shuttle did not dock to the vessel: " + status);
                    })
                    .thenWaitUntil(() -> assertFills(helper, pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos())))
                    .thenExecute(() -> rig.dock(CLAMP));
            pushUntilWhole(steps, () -> rig.pipe(second).fill(lava, FluidAction.EXECUTE), () -> new Joined(rig.space, rig.at(corner, 2)).assertWhole(helper));
            steps.thenExecute(() -> {
                new Joined(rig.space, rig.at(corner, 2)).holds(helper, water(40_000), lava, 8 * TANK);
                takes(helper, rig.pipe(second), water(100), 100, "at the vessel's own clamp once the tank is whole");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A clamp and the tank it fills are unloaded and loaded again, in a batch of its own as the reload lets go of the chunks round it. */
    @GameTest(template = "empty", timeoutTicks = 1_200, batch = "dock_fill_reload")
    public static void aLoadedClampWaitsForTheTankAndTheTankKeepsItsWater(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_955_000, 200, 3_000), second = new BlockPos(0, 0, 5), corner = new BlockPos(0, 0, 7);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            // A vessel holds the other: a station's Anchor would keep it loaded.
            Rig rig = new Rig(helper, pos, station(1));
            FluidStack lava = new FluidStack(Fluids.LAVA, 1_000);
            StationRigs.remove(rig.space.getServer(), rig.space, pos, rig.station);
            GameTestSequence steps = rig.vessels(helper.startSequence(), row(0, 3, 4, Map.of(second, clamp())), row(0, 6, 6, cube(corner, AllBlocks.FLUID_TANK.getDefaultState())))
                    .thenExecute(() -> {
                        new Joined(rig.space, rig.blocks(1, AllBlocks.FLUID_TANK.get())).fill(helper, water(40_000), 8 * TANK);
                        Status status = rig.aboard(0, DockingClampBlockEntity.class).dock();
                        helper.assertTrue(status == Status.DOCKED, "the shuttle did not dock to the vessel: " + status);
                    })
                    .thenWaitUntil(() -> assertFills(helper, pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos())));
            VesselReloads.reload(helper, steps, rig.space, () -> rig.ship(0));
            pushUntilWhole(steps, () -> pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos()).fill(lava, FluidAction.EXECUTE),
                    () -> new Joined(rig.space, rig.blocks(0, AllBlocks.FLUID_TANK.get())).assertWhole(helper));
            steps.thenExecute(() -> {
                new Joined(rig.space, rig.blocks(0, AllBlocks.FLUID_TANK.get())).holds(helper, water(40_000), lava, 8 * TANK);
                takes(helper, pipe(rig.space, rig.aboard(0, DockingClampBlockEntity.class).getBlockPos()), water(100), 100, "once the tank is whole");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** A block a datapack names in {@code #void_reclaimer:dock_fills} is filled too: the test pack names the Electrolyzer. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockADatapackNamesIsFilledToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_956_000, 200, 3_000), named = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            Rig rig = new Rig(helper, pos, station(1), row(0, 3, 4, Map.of(named, ModBlocks.ELECTROLYZER.get().defaultBlockState())));
            helper.startSequence().thenExecuteAfter(5, () -> rig.dock(CLAMP)).thenWaitUntil(() -> rig.assertFills(CLAMP)).thenExecute(() -> {
                takes(helper, rig.pipe(CLAMP), water(500), 500, "with only an Electrolyzer aboard");
                same(helper, 500, ((ElectrolyzerBlockEntity) rig.space.getBlockEntity(rig.at(named))).waterTank().getFluidAmount(), "mB in the Electrolyzer");
                rig.remove();
            }).thenSucceed();
        });
    }

    /** Pushes at every tick from this one on, until {@code whole} has passed and for a second after it, however late the plot's chunks begin to tick. */
    private static void pushUntilWhole(GameTestSequence steps, Runnable push, Runnable whole) {
        for (int tick = 0; tick < 20; tick++) {
            steps.thenExecuteAfter(tick == 0 ? 0 : 1, push);
        }
        steps.thenWaitUntil(() -> {
            push.run();
            whole.run();
        });
        for (int tick = 0; tick < 20; tick++) {
            steps.thenExecuteAfter(1, push);
        }
    }

    private static FluidStack fluid(String id) {
        return new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(id)), 1_000);
    }

    /** {@code state} 2 by 2 by 2 from {@code corner}. */
    private static Map<BlockPos, BlockState> cube(BlockPos corner, BlockState state) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        BlockPos.betweenClosed(corner, corner.offset(1, 1, 1)).forEach(at -> blocks.put(at.immutable(), state));
        return blocks;
    }

    /** {@code station} with a tank over its clamp, and a pump and a pipe down into it; {@link Rig#running} sets it going. */
    private static Map<BlockPos, BlockState> pump(Map<BlockPos, BlockState> station) {
        station.put(SOURCE, tank());
        station.put(PUMP, AllBlocks.MECHANICAL_PUMP.getDefaultState().setValue(PumpBlock.FACING, Direction.DOWN));
        station.put(PIPE, AllBlocks.GLASS_FLUID_PIPE.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        station.put(COG, AllBlocks.COGWHEEL.getDefaultState().setValue(CogWheelBlock.AXIS, Direction.Axis.Y));
        return station;
    }

    /** One tank of several blocks, as those blocks hand it out: how many tanks they are now, and what is in them. */
    private record Joined(ServerLevel level, List<BlockPos> cells) {
        private Set<IFluidHandler> tanks() {
            Set<IFluidHandler> tanks = Collections.newSetFromMap(new IdentityHashMap<>());
            // Each block of a thruster hands out an object of its own; its controller stands for it, as for DockFill.
            cells.stream().filter(at -> !PropulsionThrusters.isPart(level.getBlockEntity(at)))
                    .map(at -> level.getCapability(Capabilities.FluidHandler.BLOCK, at, null)).filter(Objects::nonNull).forEach(tanks::add);
            return tanks;
        }

        int room() {
            return tanks().stream().mapToInt(tank -> tank.getTankCapacity(0)).max().orElse(0);
        }

        private int of(FluidStack what) {
            return tanks().stream().flatMap(tank -> IntStream.range(0, tank.getTanks()).mapToObj(tank::getFluidInTank)).filter(in -> in.is(what.getFluid())).mapToInt(FluidStack::getAmount).sum();
        }

        void assertWhole(GameTestHelper helper) {
            helper.assertTrue(tanks().size() == 1, "still in pieces: " + this);
        }

        /** Puts {@code what} in, and fails unless it is one tank with {@code room}. */
        void fill(GameTestHelper helper, FluidStack what, int room) {
            helper.assertTrue(cells.size() == 8 && tanks().size() == 1 && room() == room, "before it docks it is no whole tank: " + this);
            same(helper, what.getAmount(), tanks().iterator().next().fill(what.copy(), FluidAction.EXECUTE), "mB put aboard");
        }

        /** Fails unless it is one tank with {@code room} again and has all of {@code own} and none of {@code other}. */
        void holds(GameTestHelper helper, FluidStack own, FluidStack other, int room) {
            helper.assertTrue(of(own) == own.getAmount() && of(other) == 0 && tanks().size() == 1 && room() == room,
                    "of " + own + " it has " + of(own) + " mB, and " + of(other) + " of " + other + ": " + this + ", not one with room for " + room);
        }

        @Override
        public String toString() {
            return level.getBlockState(cells.getFirst()).getBlock() + " in " + tanks().size() + " tanks: " + tanks().stream().map(tank -> tank.getFluidInTank(0) + " of " + tank.getTankCapacity(0)).toList();
        }
    }

    private static BlockState tank() {
        return ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState();
    }

    private static BlockState clamp() {
        return ModBlocks.DOCKING_CLAMP.get().defaultBlockState().setValue(DockingClampBlock.FACING, Direction.SOUTH);
    }

    private static FluidStack water(int amount) {
        return new FluidStack(Fluids.WATER, amount);
    }

    private static IFluidHandler pipe(ServerLevel level, BlockPos at) {
        IFluidHandler pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        if (pipe == null) {
            throw new IllegalStateException("no pipe goes on " + level.getBlockState(at));
        }
        return pipe;
    }

    /** For a {@code thenWaitUntil}: fails until the vessel's tanks have settled after it was docked, and one of them has room for water. */
    private static void assertFills(GameTestHelper helper, IFluidHandler pipe) {
        helper.assertTrue(pipe.fill(water(1), FluidAction.SIMULATE) == 1, "it takes no water yet");
    }

    /** Asked first and then done, {@code amount} each time. */
    private static void takes(GameTestHelper helper, IFluidHandler pipe, FluidStack offered, int amount, String when) {
        same(helper, amount, pipe.fill(offered, FluidAction.SIMULATE), "mB it says it takes " + when);
        same(helper, amount, pipe.fill(offered, FluidAction.EXECUTE), "mB it took " + when);
    }

    private static void same(GameTestHelper helper, int expected, int found, String what) {
        helper.assertTrue(expected == found, found + " " + what + ", not " + expected);
    }

    private static void reads(GameTestHelper helper, Rig rig, State state, long stored, long capacity) {
        var reading = rig.clamp(CLAMP).filling();
        helper.assertTrue(reading != null && reading.state() == state && reading.stored() == stored && reading.capacity() == capacity,
                "it reads " + reading + ", not " + state + " with " + stored + " of " + capacity);
    }

    /** The goggles' lines, as the keys after {@code goggles.void_reclaimer.}. */
    private static List<String> says(com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation block) {
        List<Component> lines = new ArrayList<>();
        block.addToGoggleTooltip(lines, false);
        List<String> keys = new ArrayList<>();
        lines.forEach(line -> keysOf(line, keys));
        return keys;
    }

    private static void keysOf(Component line, List<String> keys) {
        if (line.getContents() instanceof TranslatableContents text && text.getKey().startsWith("goggles.void_reclaimer.")) {
            keys.add(text.getKey().substring("goggles.void_reclaimer.".length()));
        }
        line.getSiblings().forEach(more -> keysOf(more, keys));
    }

    /** What stands on the station's deck: one clamp, or more of them 4 apart. */
    private static Map<BlockPos, BlockState> station(int clamps) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        IntStream.rangeClosed(1, 4 * (clamps - 1)).forEach(x -> blocks.put(new BlockPos(x, 0, 1), Blocks.STONE.defaultBlockState()));
        IntStream.range(0, clamps).forEach(i -> blocks.put(CLAMP.east(4 * i), clamp()));
        return blocks;
    }

    /** A vessel: a row of stone at {@code x} from {@code from} to {@code to} along z, and {@code more}. */
    private static Map<BlockPos, BlockState> row(int x, int from, int to, Map<BlockPos, BlockState> more) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        IntStream.rangeClosed(from, to).forEach(z -> blocks.put(new BlockPos(x, 0, z), Blocks.STONE.defaultBlockState()));
        blocks.putAll(more);
        return blocks;
    }

    /** A station with Docking Clamps and the vessels before them, not docked yet. Places are counted from the Anchor. */
    private static final class Rig {
        private final GameTestHelper helper;
        final ServerLevel space;
        private final BlockPos pos;
        private final String station;
        private final List<String> vessels = new ArrayList<>();

        @SafeVarargs
        Rig(GameTestHelper helper, BlockPos pos, Map<BlockPos, BlockState> onStation, Map<BlockPos, BlockState>... onVessels) {
            this.helper = helper;
            this.space = TestPlayers.deepSpace(helper);
            this.pos = pos;
            this.station = "vr_test_" + pos.getX() + "_station";
            var built = StationRigs.anchorStation(space.getServer(), space, pos, station, 1, (level, deck) -> onStation.forEach((at, state) -> level.setBlockAndUpdate(pos.offset(at), state)));
            helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
            for (Map<BlockPos, BlockState> blocks : onVessels) {
                vessel(blocks);
            }
        }

        /** Builds one more vessel. */
        void vessel(Map<BlockPos, BlockState> blocks) {
            blocks.forEach((at, state) -> space.setBlockAndUpdate(pos.offset(at), state));
            assemble(blocks);
        }

        /**
         * Builds more vessels, each a while after its blocks were set, and goes on when all their tanks run: a Create tank remembers where it
         * stood from its first tick on, and only one that does comes apart and joins again in another place, as every tank in a real game.
         */
        @SafeVarargs
        final GameTestSequence vessels(GameTestSequence steps, Map<BlockPos, BlockState>... each) {
            int first = vessels.size();
            return steps.thenExecute(() -> List.of(each).forEach(blocks -> blocks.forEach((at, state) -> space.setBlockAndUpdate(pos.offset(at), state))))
                    .thenWaitUntil(() -> List.of(each).forEach(blocks -> blocks.keySet().forEach(at -> PlotTicks.assertTicks(helper, space, "the blocks", pos.offset(at)))))
                    .thenExecuteAfter(5, () -> List.of(each).forEach(this::assemble))
                    .thenWaitUntil(() -> IntStream.range(first, first + each.length).forEach(i -> PlotTicks.assertAboard(helper, ship(i), vessels.get(i))))
                    .thenExecuteAfter(20, () -> {});
        }

        private void assemble(Map<BlockPos, BlockState> blocks) {
            List<BlockPos> cells = blocks.keySet().stream().map(at -> pos.offset(at).immutable()).toList();
            BoundingBox3i round = new BoundingBox3i(cells.getFirst(), cells.getFirst());
            cells.forEach(at -> round.expandTo(at.getX(), at.getY(), at.getZ()));
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, cells.getFirst(), cells, round);
            helper.assertTrue(ship != null, "no vessel");
            vessels.add("vr_test_" + pos.getX() + "_vessel_" + vessels.size());
            ship.setName(vessels.getLast());
        }

        void removeVessel(int vessel) {
            StationRigs.remove(space.getServer(), space, pos, vessels.get(vessel));
        }

        /** Fills the tank of {@link #pump} and sets its pump going, and goes on once it turns. */
        GameTestSequence running(GameTestSequence steps, FluidStack what) {
            return steps.thenExecuteAfter(5, () -> {
                same(helper, what.getAmount(), tank(SOURCE).handler().fill(what.copy(), FluidAction.EXECUTE), "mB put in the station's tank");
                space.setBlockAndUpdate(at(MOTOR), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.UP));
            }).thenWaitUntil(() -> {
                PlotTicks.assertTicks(helper, space, "the pump", at(PUMP));
                helper.assertTrue(((KineticBlockEntity) space.getBlockEntity(at(PUMP))).getSpeed() != 0, "the pump does not turn");
            });
        }

        /** Where the block {@code from} the Anchor is in the station's plot; a docked vessel's blocks too. */
        BlockPos at(BlockPos from) {
            return StationRigs.anchorOf(space, station).getBlockPos().offset(from);
        }

        /** The blocks of a cube {@code side} long from {@code from}, in the station's plot. */
        List<BlockPos> at(BlockPos from, int side) {
            return BlockPos.betweenClosedStream(at(from), at(from).offset(side - 1, side - 1, side - 1)).map(BlockPos::immutable).toList();
        }

        /** A vessel that is its own ship. */
        ServerSubLevel ship(int vessel) {
            ServerSubLevel ship = StationGameTests.shipNamed(space, vessels.get(vessel));
            helper.assertTrue(ship != null, vessels.get(vessel) + " is no ship");
            return ship;
        }

        /** Where the blocks of a kind are aboard a vessel that is its own ship. */
        List<BlockPos> blocks(int vessel, Block block) {
            return Ships.entitiesOf(space, ship(vessel)).stream().filter(entity -> entity.getBlockState().is(block)).map(BlockEntity::getBlockPos).toList();
        }

        DockingClampBlockEntity clamp(BlockPos from) {
            return (DockingClampBlockEntity) space.getBlockEntity(at(from));
        }

        IFluidHandler pipe(BlockPos from) {
            return DockFillGameTests.pipe(space, at(from));
        }

        void assertFills(BlockPos from) {
            DockFillGameTests.assertFills(helper, pipe(from));
        }

        /** What a tank itself hands out. */
        IFluidHandler fluid(BlockPos from) {
            return space.getCapability(Capabilities.FluidHandler.BLOCK, at(from), null);
        }

        StrappedTankBlockEntity tank(BlockPos from) {
            BlockEntity found = space.getBlockEntity(at(from));
            helper.assertTrue(found instanceof StrappedTankBlockEntity, "no tank at " + from.toShortString() + " from the Anchor: " + space.getBlockState(at(from)));
            return (StrappedTankBlockEntity) found;
        }

        /** The one block entity of a kind aboard a vessel that is its own ship. */
        <T> T aboard(int vessel, Class<T> type) {
            List<T> found = Ships.entitiesOf(space, ship(vessel)).stream().filter(type::isInstance).map(type::cast).toList();
            helper.assertTrue(found.size() == 1, found.size() + " of " + type.getSimpleName() + " aboard " + vessels.get(vessel));
            return found.getFirst();
        }

        void dock(BlockPos at) {
            Status status = clamp(at).dock();
            helper.assertTrue(status == Status.DOCKED, "the vessel did not dock: " + status);
        }

        void release(BlockPos at) {
            Status status = clamp(at).release();
            helper.assertTrue(status == Status.RELEASED, "the vessel was not let go: " + status);
        }

        void remove() {
            List<String> all = new ArrayList<>(vessels);
            all.add(station);
            for (String name : all) {
                if (StationGameTests.shipNamed(space, name) != null) {
                    StationRigs.remove(space.getServer(), space, pos, name);
                }
            }
        }
    }
}
