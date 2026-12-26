package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity.CreativeSmartFluidTank;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.DockFillGameTests.Joined;
import com.voidreclaimer.gametest.ships.DockFillGameTests.Rig;
import com.voidreclaimer.ship.MovedTanks;
import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** A tank of several blocks keeps its fluid, to the drop, and stays one tank wherever its ship's blocks are moved ({@code ship/MovedTanks}). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class MovedTankGameTests {
    private static final String STEEL = "tfmg:steel_fluid_tank", CREATE = "create:fluid_tank", VESSEL = "createpropulsion:platinum_fluid_vessel";
    private static final List<String> KINDS = List.of(CREATE, "create:creative_fluid_tank", STEEL, "tfmg:aluminum_fluid_tank", "tfmg:cast_iron_fluid_tank",
            "createpropulsion:platinum_fluid_tank", VESSEL);
    private static final FluidStack NONE = new FluidStack(Fluids.LAVA, 1);

    private MovedTankGameTests() {}

    /** The tanks land over a chunk border of the station's plot, and leave into one chunk of their own. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void noKindOfTankLosesFluidDockingOverAChunkBorder(GameTestHelper helper) {
        dockAndLeave(helper, new BlockPos(48_000, 200, -60_008), 7, true);
    }

    /** The tanks land in one chunk of the station's plot, and leave over a border of their own. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void noKindOfTankLosesFluidLeavingOverAChunkBorder(GameTestHelper helper) {
        dockAndLeave(helper, new BlockPos(49_008, 200, -60_008), 10, false);
    }

    /**
     * One vessel of each kind, its tank from {@code z} on; {@code docksOver} says which of the two moves takes it over a chunk border. Its places
     * are nearer than most tests': two million blocks out the station shifted a little at each docking, and the seventh vessel was off the clamp.
     */
    @SuppressWarnings("unchecked")
    private static void dockAndLeave(GameTestHelper helper, BlockPos pos, int z, boolean docksOver) {
        TestAreas.inEntityTickingArea(helper, pos, 24, () -> {
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(KINDS.size()));
            FluidStack[] own = new FluidStack[KINDS.size()];
            Map<BlockPos, BlockState>[] vessels = IntStream.range(0, own.length).mapToObj(i -> DockFillGameTests.row(4 * i, 3, z - 1,
                    DockFillGameTests.cube(new BlockPos(4 * i, 0, z), block(helper, KINDS.get(i)).defaultBlockState()))).toArray(Map[]::new);
            IntFunction<Joined> docked = i -> new Joined(rig.space, rig.at(new BlockPos(4 * i, 0, z), 2));
            IntFunction<Joined> away = i -> new Joined(rig.space, rig.blocks(i, block(helper, KINDS.get(i))));
            GameTestSequence steps = rig.vessels(helper.startSequence(), vessels).thenExecute(() -> {
                for (int i = 0; i < own.length; i++) {
                    own[i] = filled(helper, away.apply(i));
                    rig.dock(DockFillGameTests.CLAMP.east(4 * i));
                    savedWhole(helper, docked.apply(i), own[i], docksOver, "as it docks");
                }
            });
            whole(helper, steps, own, docked);
            steps.thenExecute(() -> {
                for (int i = 0; i < own.length; i++) {
                    rig.release(DockFillGameTests.CLAMP.east(4 * i));
                    savedWhole(helper, away.apply(i), own[i], !docksOver, "as it leaves");
                }
            });
            whole(helper, steps, own, away);
            steps.thenExecute(rig::remove).thenSucceed();
        });
    }

    /** A vessel that comes to the clamp a quarter turn round lands turned: another block of the tank is at its lowest corner then. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aTankThatDocksAQuarterTurnRoundKeepsItsFluid(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_966_000, 200, 3_000), bow = new BlockPos(0, 0, 3), corner = new BlockPos(0, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 12, () -> {
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(1));
            Block steel = block(helper, STEEL);
            FluidStack[] own = new FluidStack[1];
            IntFunction<Joined> docked = i -> new Joined(rig.space,
                    DockFillGameTests.cube(corner, steel.defaultBlockState()).keySet().stream().map(at -> rig.at(bow.offset(StationMath.rotateY(at.subtract(bow), 1)))).toList());
            GameTestSequence steps = rig.vessels(helper.startSequence(), DockFillGameTests.row(0, 3, 5, DockFillGameTests.cube(corner, steel.defaultBlockState()))).thenExecute(() -> {
                own[0] = filled(helper, new Joined(rig.space, rig.blocks(0, steel)));
                Vector3d about = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 3.5);
                Quaterniond turn = new Quaterniond().rotateY(Math.PI / 2);
                RigidBodyHandle.of(rig.ship(0)).teleport(turn.transform(new Vector3d(rig.ship(0).logicalPose().position()).sub(about)).add(about), turn);
            }).thenExecuteAfter(5, () -> {
                rig.dock(DockFillGameTests.CLAMP);
                savedWhole(helper, docked.apply(0), own[0], false, "as it docks turned");
            });
            whole(helper, steps, own, docked);
            steps.thenExecute(rig::remove).thenSucceed();
        });
    }

    /** A ship made of full tanks and set down again at every quarter turn, by the way every ship is: a square one, and one that lies along its length. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShipMadeAndSetDownAtAnyTurnKeepsItsTanksWhole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_967_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 24, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            List<String> kinds = List.of(CREATE, STEEL, VESSEL);
            List<BlockPos> at = new ArrayList<>();
            List<List<BlockPos>> cells = new ArrayList<>();
            for (int i = 0; i < 4 * kinds.size(); i++) {
                BlockPos corner = pos.offset(8 * (i % 4) - 14, 0, 8 * (i / 4) - 10);
                BlockState state = block(helper, kinds.get(i / 4)).defaultBlockState();
                boolean lies = i / 4 == 2;
                BlockPos far = corner.offset(1, lies ? 1 : 2, lies ? 2 : 1);
                at.add(corner);
                cells.add(BlockPos.betweenClosedStream(corner, far).map(BlockPos::immutable).toList());
                cells.get(i).forEach(cell -> space.setBlockAndUpdate(cell, lies ? state.setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z) : state));
            }
            FluidStack[] own = new FluidStack[at.size()];
            ServerSubLevel[] ships = new ServerSubLevel[own.length];
            IntFunction<Joined> aboard = i -> new Joined(space, cells.get(i).stream().map(cell -> ships[i].getPlot().getCenterBlock().offset(cell.subtract(at.get(i)))).toList());
            IntFunction<Joined> down = i -> new Joined(space, cells.get(i).stream().map(cell -> at.get(i).offset(StationMath.rotateY(cell.subtract(at.get(i)), i % 4))).toList());
            GameTestSequence steps = helper.startSequence().thenWaitUntil(() -> cells.forEach(tank -> new Joined(space, tank).assertWhole(helper))).thenExecuteAfter(5, () -> {
                for (int i = 0; i < own.length; i++) {
                    own[i] = filled(helper, new Joined(space, cells.get(i)));
                    BoundingBox3i round = new BoundingBox3i(at.get(i), at.get(i));
                    cells.get(i).forEach(cell -> round.expandTo(cell.getX(), cell.getY(), cell.getZ()));
                    ships[i] = SubLevelAssemblyHelper.assembleBlocks(space, at.get(i), cells.get(i), round);
                    savedWhole(helper, aboard.apply(i), own[i], null, "as the ship is made");
                }
            });
            whole(helper, steps, own, aboard);
            steps.thenExecute(() -> {
                for (int i = 0; i < own.length; i++) {
                    SimAssemblyHelper.disassembleSubLevel(space, ships[i], ships[i].getPlot().getCenterBlock(), at.get(i), StationMath.blockRotation(i % 4), false);
                    savedWhole(helper, down.apply(i), own[i], null, "as it is set down " + i % 4 + " quarter turns round");
                }
            });
            whole(helper, steps, own, down);
            steps.thenExecute(() -> IntStream.range(0, own.length).forEach(i -> down.apply(i).cells().forEach(cell -> space.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState())))).thenSucceed();
        });
    }

    /** A tank the station built on to while its vessel was docked is parted as the vessel leaves: what is in the two then is what was in the one. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aTankTheStationBuiltOnToIsPartedWithNothingLostOrMade(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_968_000, 200, 3_000), corner = new BlockPos(0, 0, 5);
        TestAreas.inEntityTickingArea(helper, pos, 12, () -> {
            Map<BlockPos, BlockState> station = DockFillGameTests.station(1);
            // An arm over the vessel, for what the station builds there to hang on: Sable makes loose blocks a ship of their own.
            List.of(new BlockPos(0, 1, 2), new BlockPos(0, 2, 2), new BlockPos(0, 2, 3), new BlockPos(0, 2, 4)).forEach(at -> station.put(at, Blocks.STONE.defaultBlockState()));
            Rig rig = new Rig(helper, pos, station);
            BlockState tank = AllBlocks.FLUID_TANK.getDefaultState();
            List<BlockPos> top = List.of(corner.above(2), corner.offset(1, 2, 0), corner.offset(0, 2, 1), corner.offset(1, 2, 1));
            FluidStack[] own = new FluidStack[1];
            GameTestSequence steps = rig.vessels(helper.startSequence(), DockFillGameTests.row(0, 3, 4, DockFillGameTests.cube(corner, tank))).thenExecute(() -> {
                own[0] = filled(helper, new Joined(rig.space, rig.blocks(0, tank.getBlock())));
                rig.dock(DockFillGameTests.CLAMP);
            });
            whole(helper, steps, own, i -> new Joined(rig.space, rig.at(corner, 2)));
            steps.thenExecute(() -> top.forEach(at -> rig.space.setBlockAndUpdate(rig.at(at), tank))).thenExecuteAfter(10, () -> {
                List<BlockPos> all = new ArrayList<>(rig.at(corner, 2));
                top.forEach(at -> all.add(rig.at(at)));
                new Joined(rig.space, all).holds(helper, own[0], NONE, 12 * 8_000);
                rig.release(DockFillGameTests.CLAMP);
            }).thenWaitUntil(() -> {
                PlotTicks.assertAboard(helper, rig.ship(0), "the vessel");
                new Joined(rig.space, rig.blocks(0, tank.getBlock())).assertWhole(helper);
                new Joined(rig.space, top.stream().map(rig::at).toList()).assertWhole(helper);
            }).thenExecuteAfter(10, () -> {
                Joined left = new Joined(rig.space, rig.blocks(0, tank.getBlock())), stays = new Joined(rig.space, top.stream().map(rig::at).toList());
                helper.assertTrue(left.cells().size() == 8 && left.room() == 8 * 8_000 && stays.room() == 4 * 8_000, "not a tank each: " + left + " and " + stays);
                DockFillGameTests.same(helper, own[0].getAmount(), left.of(own[0]) + stays.of(own[0]), "mB in the two, " + left + " and " + stays);
                rig.remove();
            }).thenSucceed();
        });
    }

    /**
     * A tank put down in another place with its blocks still naming the old one, as a ship's comes through the portal, and made a ship in the
     * same tick: it is no whole tank to move and none to split, so its fluid stays in the one block for Create to join them round.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTankThatStillNamesThePlaceItLeftIsLeftToCreate(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_970_000, 200, 3_000), there = pos.east(6);
        TestAreas.inEntityTickingArea(helper, pos, 10, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            List<BlockPos> cells = List.copyOf(DockFillGameTests.cube(pos, Blocks.STONE.defaultBlockState()).keySet());
            cells.forEach(cell -> space.setBlockAndUpdate(cell, AllBlocks.FLUID_TANK.getDefaultState()));
            FluidStack[] own = new FluidStack[1];
            ServerSubLevel[] ship = new ServerSubLevel[1];
            Supplier<Joined> aboard = () -> new Joined(space, cells.stream().map(cell -> ship[0].getPlot().getCenterBlock().offset(cell.subtract(pos))).toList());
            helper.startSequence().thenWaitUntil(() -> new Joined(space, cells).assertWhole(helper)).thenExecuteAfter(5, () -> {
                own[0] = filled(helper, new Joined(space, cells));
                List<CompoundTag> tags = cells.stream().map(cell -> space.getBlockEntity(cell).saveWithoutMetadata(space.registryAccess())).toList();
                List<BlockState> states = cells.stream().map(space::getBlockState).toList();
                cells.forEach(cell -> space.setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState()));
                List<BlockPos> landed = cells.stream().map(cell -> cell.offset(there.subtract(pos))).toList();
                IntStream.range(0, landed.size()).forEach(i -> {
                    space.setBlock(landed.get(i), states.get(i), 2);
                    space.getBlockEntity(landed.get(i)).loadWithComponents(tags.get(i), space.registryAccess());
                });
                ship[0] = SubLevelAssemblyHelper.assembleBlocks(space, there, landed, new BoundingBox3i(there, there.offset(1, 1, 1)));
                FluidStack in = ((FluidTankBlockEntity) space.getBlockEntity(ship[0].getPlot().getCenterBlock())).getTankInventory().getFluid();
                helper.assertTrue(FluidStack.matches(in, own[0]), "in its one block is " + in + ", not " + own[0]);
            }).thenWaitUntil(() -> {
                PlotTicks.assertTicks(helper, space, "the tank", aboard.get().cells().toArray(BlockPos[]::new));
                aboard.get().assertWhole(helper);
            }).thenExecuteAfter(10, () -> {
                aboard.get().holds(helper, own[0], NONE, 8 * 8_000);
                SubLevelContainer.getContainer(space).removeSubLevel(ship[0], SubLevelRemovalReason.REMOVED);
            }).thenSucceed();
        });
    }

    /** TFMG's Blast Stove is a tank of Create's by its class and is left to TFMG: once its ship is made, what goes into any block of it is the stove's. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBlastStoveIsLeftToTfmg(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_989_000, 200, 3_000);
        TestAreas.inEntityTickingArea(helper, pos, 10, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Map<BlockPos, BlockState> stove = DockFillGameTests.cube(pos, block(helper, "tfmg:blast_stove").defaultBlockState());
            List<BlockPos> cells = List.copyOf(stove.keySet());
            stove.forEach(space::setBlockAndUpdate);
            ServerSubLevel[] ship = new ServerSubLevel[1];
            Supplier<List<BlockPos>> aboard = () -> cells.stream().map(cell -> ship[0].getPlot().getCenterBlock().offset(cell.subtract(pos))).toList();
            helper.startSequence().thenWaitUntil(() -> assertJoined(helper, space, cells)).thenExecuteAfter(5, () ->
                    ship[0] = SubLevelAssemblyHelper.assembleBlocks(space, pos, cells, new BoundingBox3i(pos, pos.offset(1, 1, 1)))
            ).thenWaitUntil(() -> PlotTicks.assertTicks(helper, space, "the stove", aboard.get().toArray(BlockPos[]::new))).thenExecuteAfter(10, () -> {
                assertJoined(helper, space, aboard.get());
                BlockPos corner = ship[0].getPlot().getCenterBlock();
                IFluidHandler far = space.getCapability(Capabilities.FluidHandler.BLOCK, corner.offset(1, 1, 1), Direction.UP);
                int in = far.fill(DockFillGameTests.water(1_000), IFluidHandler.FluidAction.EXECUTE);
                IFluidHandler own = space.getCapability(Capabilities.FluidHandler.BLOCK, corner, Direction.UP);
                int there = IntStream.range(0, own.getTanks()).map(tank -> own.getFluidInTank(tank).getAmount()).sum();
                helper.assertTrue(in == 1_000 && there == 1_000, "of 1000 mB its far corner took " + in + " and the stove has " + there);
                helper.assertTrue(MovedTanks.among(space, space, aboard.get(), UnaryOperator.identity()) == null, "a Blast Stove is moved as a tank");
                SubLevelContainer.getContainer(space).removeSubLevel(ship[0], SubLevelRemovalReason.REMOVED);
            }).thenSucceed();
        });
    }

    private static void assertJoined(GameTestHelper helper, ServerLevel level, List<BlockPos> cells) {
        long tanks = cells.stream().map(cell -> ((FluidTankBlockEntity) level.getBlockEntity(cell)).getController()).distinct().count();
        helper.assertTrue(tanks == 1, "the stove is in " + tanks + " pieces");
    }

    /** What stands on a tank and makes it a boiler or a distillation tower still does once it has docked. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBoilerAndADistillationTowerStillAreOnesDocked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_969_000, 200, 3_000), boiler = new BlockPos(0, 0, 4), tower = new BlockPos(0, 0, 6);
        TestAreas.inEntityTickingArea(helper, pos, 12, () -> {
            Rig rig = new Rig(helper, pos, DockFillGameTests.station(1));
            Map<BlockPos, BlockState> vessel = DockFillGameTests.row(0, 3, 3, Map.of(boiler, AllBlocks.FLUID_TANK.getDefaultState(), boiler.south(), Blocks.STONE.defaultBlockState()));
            vessel.put(boiler.west(), AllBlocks.STEAM_ENGINE.getDefaultState().setValue(SteamEngineBlock.FACE, AttachFace.WALL).setValue(SteamEngineBlock.FACING, Direction.WEST));
            vessel.putAll(DockFillGameTests.cube(tower, block(helper, STEEL).defaultBlockState()));
            rig.vessels(helper.startSequence(), vessel).thenExecute(() -> {
                BlockPos aboard = rig.blocks(0, block(helper, STEEL)).stream().min(BlockPos::compareTo).orElseThrow();
                rig.space.setBlockAndUpdate(aboard.west(), block(helper, "tfmg:steel_distillation_controller").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
                stands(helper, rig.space, rig.blocks(0, AllBlocks.FLUID_TANK.get()).getFirst(), aboard, "before it docks");
            }).thenExecuteAfter(5, () -> {
                rig.dock(DockFillGameTests.CLAMP);
                stands(helper, rig.space, rig.at(boiler), rig.at(tower), "as it docks");
            }).thenWaitUntil(() -> PlotTicks.assertTicks(helper, rig.space, "the tank", rig.at(tower))).thenExecuteAfter(25, () -> {
                stands(helper, rig.space, rig.at(boiler), rig.at(tower), "docked");
                rig.remove();
            }).thenSucceed();
        });
    }

    private static void stands(GameTestHelper helper, ServerLevel level, BlockPos boiler, BlockPos tower, String when) {
        helper.assertTrue(level.getBlockEntity(boiler) instanceof FluidTankBlockEntity tank && tank.boiler.isActive(), "the tank with an engine is no boiler " + when);
        BlockEntity steel = level.getBlockEntity(tower);
        try {
            helper.assertTrue(steel.getClass().getField("isDistillationTower").getBoolean(steel), "the tank with a distillation controller is no tower " + when);
        } catch (ReflectiveOperationException e) {
            helper.fail("TFMG's steel tank no longer says whether it is a tower: " + e);
        }
    }

    private static Block block(GameTestHelper helper, String id) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        helper.assertTrue(block != Blocks.AIR, "there is no " + id);
        return block;
    }

    /** Fills {@code tank} five eighths full, more than any piece of it holds, or a creative one with what it never runs out of; and says with what. */
    private static FluidStack filled(GameTestHelper helper, Joined tank) {
        tank.assertWhole(helper);
        FluidStack own = DockFillGameTests.water(tank.room() / 8 * 5);
        for (BlockPos cell : tank.cells()) {
            if (tank.level().getBlockEntity(cell) instanceof FluidTankBlockEntity block && block.isController() && block.getTankInventory() instanceof CreativeSmartFluidTank creative) {
                creative.setContainedFluid(own);
                return own.copyWithAmount(tank.room());
            }
        }
        tank.fill(helper, own, tank.room());
        return own;
    }

    /**
     * What a save in this very tick would hold: every block in its place, one tank with the lowest corner ruling it and all the fluid in that block.
     * {@code over}: whether the blocks lie over a chunk border, or null for either.
     */
    private static void savedWhole(GameTestHelper helper, Joined tank, FluidStack own, Boolean over, String when) {
        BlockPos corner = tank.cells().stream().min(BlockPos::compareTo).orElseThrow();
        String what = tank.level().getBlockState(corner).getBlock() + " " + when;
        helper.assertTrue(over == null || over == tank.cells().stream().map(ChunkPos::new).distinct().count() > 1, what + (over == Boolean.TRUE ? " is in one chunk" : " is over a chunk border") + ": " + tank.cells());
        for (BlockPos cell : tank.cells()) {
            BlockEntity block = tank.level().getBlockEntity(cell);
            helper.assertTrue(block instanceof FluidTankBlockEntity, what + ": no tank at " + cell + " but " + tank.level().getBlockState(cell));
            CompoundTag saved = block.saveWithFullMetadata(tank.level().registryAccess());
            helper.assertTrue(NbtUtils.readBlockPos(saved, "LastKnownPos").filter(cell::equals).isPresent(), what + ": the block at " + cell + " would come apart: " + saved);
            if (cell.equals(corner)) {
                FluidStack in = FluidStack.parseOptional(tank.level().registryAccess(), saved.getCompound("TankContent").getCompound("Fluid"));
                helper.assertTrue(!saved.contains("Controller") && FluidStack.matches(in, own), what + ": at its corner is " + saved + ", not all of " + own);
            } else {
                helper.assertTrue(NbtUtils.readBlockPos(saved, "Controller").filter(corner::equals).isPresent() && !saved.contains("TankContent"), what + ": the block at " + cell + " is not ruled from " + corner + ": " + saved);
            }
        }
    }

    /** Waits until the tanks run, and half a second more, and fails unless each is one tank with all its fluid. */
    private static void whole(GameTestHelper helper, GameTestSequence steps, FluidStack[] own, IntFunction<Joined> tanks) {
        steps.thenWaitUntil(() -> IntStream.range(0, own.length).forEach(i -> {
            Joined tank = tanks.apply(i);
            PlotTicks.assertTicks(helper, tank.level(), "the tank", tank.cells().toArray(BlockPos[]::new));
        })).thenExecuteAfter(10, () -> IntStream.range(0, own.length).forEach(i -> {
            Joined tank = tanks.apply(i);
            boolean twice = BuiltInRegistries.BLOCK.getKey(tank.level().getBlockState(tank.cells().getFirst()).getBlock()).getPath().startsWith("platinum");
            tank.holds(helper, own[i], NONE, tank.cells().size() * (twice ? 16_000 : 8_000));
            savedWhole(helper, tank, own[i], null, "half a second on");
        }));
    }
}
