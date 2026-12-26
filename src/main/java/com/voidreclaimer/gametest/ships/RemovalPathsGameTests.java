package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.ships.RemovalPaths.Path;
import com.voidreclaimer.gametest.ships.RemovalPaths.Subject;
import com.voidreclaimer.registry.ModBlocks;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Item-holding blocks taken through every removal by one call ({@link RemovalPaths}): each item they held ends up exactly once, wherever it
 * went, and what a body broke or salvaged in zero-G lies at rest, what the block held as well as its loot ({@code space/ZeroGDrops}). A
 * Spinner and a vanilla chest are not salvageable, so salvage is skipped for them by name; an Uplink Seat (salvageable in the GameTest
 * pack) goes through all six, its shields at rest.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class RemovalPathsGameTests {
    private RemovalPathsGameTests() {}

    private static final String NOT_SALVAGEABLE = "not in #void_reclaimer:salvageable";

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRelicLockerKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(936_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("relic locker", () -> ModBlocks.RELIC_LOCKER.get().defaultBlockState(), entity -> {
                    ((Container) entity).setItem(0, new ItemStack(Items.DIAMOND, 3));
                    ((Container) entity).setItem(5, new ItemStack(Items.EMERALD, 2));
                })));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anUplinkSeatKeepsEveryShieldOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(937_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("uplink seat", () -> ModBlocks.UPLINK_SEAT.get().defaultBlockState(), entity -> {
                    var registries = entity.getLevel().registryAccess();
                    CompoundTag shields = new CompoundTag();
                    shields.put("ion_shield", new ItemStack(Items.DIAMOND).save(registries));
                    ListTag kept = new ListTag();
                    kept.add(new ItemStack(Items.EMERALD, 2).save(registries));
                    shields.put("kept_ion_shields", kept);
                    entity.loadCustomOnly(shields, registries);
                })));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTableKeepsItsItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_873_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("table", () -> ModBlocks.TABLE.get().defaultBlockState(), entity -> ((com.voidreclaimer.hull.TableBlockEntity) entity).slot().setStackInSlot(0, new ItemStack(Items.DIAMOND)))
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    /** On a pad, made, and held for want of room. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPoweredPressKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_919_160, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("powered press", () -> ModBlocks.POWERED_PRESS.get().defaultBlockState(), entity -> {
                    var slots = ((com.voidreclaimer.machine.HoldsItems) entity).inventory();
                    slots.setStackInSlot(0, new ItemStack(Items.DIAMOND));
                    slots.setStackInSlot(5, new ItemStack(Items.EMERALD, 2));
                    slots.setStackInSlot(12, new ItemStack(Items.QUARTZ, 3));
                }).skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aRecyclerKeepsItsItemsOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_777_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("recycler", () -> ModBlocks.RECYCLER.get().defaultBlockState(),
                        entity -> ((com.voidreclaimer.machine.HoldsItems) entity).inventory().setStackInSlot(0, new ItemStack(Items.DIAMOND, 3)))
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    /** The Tool Hooks are the same block with fewer places. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWallShelfKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_737_000, 200, 6_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("wall_shelf", () -> ModBlocks.WALL_SHELF.get().defaultBlockState(), entity -> {
                    var slots = ((com.voidreclaimer.hull.ShelfBlockEntity) entity).slots();
                    slots.setStackInSlot(0, new ItemStack(Items.DIAMOND));
                    slots.setStackInSlot(5, new ItemStack(Items.EMERALD));
                }).skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCrewLockerKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        stowage(helper, new BlockPos(1_902_000, 200, 3_000), "crew locker", ModBlocks.CREW_LOCKER.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMedicineCabinetKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        stowage(helper, new BlockPos(1_903_000, 200, 3_000), "medicine cabinet", ModBlocks.MEDICINE_CABINET.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPartsShelfKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        stowage(helper, new BlockPos(1_922_000, 200, 3_000), "parts shelf", ModBlocks.PARTS_SHELF.get());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCargoCrateKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        stowage(helper, new BlockPos(1_904_000, 200, 3_000), "cargo crate", ModBlocks.CARGO_CRATE.get());
    }

    private static void stowage(GameTestHelper helper, BlockPos pos, String name, net.minecraft.world.level.block.Block block) {
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos, Subject.of(name, block::defaultBlockState, entity -> {
            ((Container) entity).setItem(0, new ItemStack(Items.DIAMOND, 3));
            ((Container) entity).setItem(8, new ItemStack(Items.EMERALD, 2));
        }).skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    /** Its lower half has the set; the upper one stands on it, and goes with it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSuitRackKeepsItsSetOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_729_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("suit rack", () -> ModBlocks.SUIT_RACK.get().defaultBlockState(), entity -> {
                    entity.getLevel().setBlock(entity.getBlockPos().above(), entity.getBlockState().setValue(com.voidreclaimer.hull.SuitRackBlock.HALF,
                            net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
                    var mount = new com.voidreclaimer.body.BodyData.Mount("core", com.voidreclaimer.api.body.ModuleKind.STORAGE, 0);
                    ((com.voidreclaimer.hull.SuitRackBlockEntity) entity).hang(java.util.List.of(new com.voidreclaimer.body.ModuleSet.Piece(mount, new ItemStack(Items.DIAMOND)),
                            new com.voidreclaimer.body.ModuleSet.Piece(mount, new ItemStack(Items.EMERALD))));
                }).skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    /** Whole and in a shape: its cover is one item, once, however it goes, and aboard a station it still shines. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCoverFrameKeepsItsCoverOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_760_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("cover frame", () -> ModBlocks.COVER_FRAMES.get("cover_frame").block().get().defaultBlockState(), RemovalPathsGameTests::glowing)
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShapedCoverFrameKeepsItsCoverOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_763_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("shaped cover frame", () -> ModBlocks.COVER_FRAMES.get("cover_frame").shaped().get().defaultBlockState(), RemovalPathsGameTests::glowing)
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    private static void glowing(net.minecraft.world.level.block.entity.BlockEntity entity) {
        ((com.voidreclaimer.hull.CoverFrameBlockEntity) entity).cover(Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE));
    }

    /** Aboard a station and set down again, a Strapped Fuel Tank of three pieces has what was in it, once. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aStrappedTankKeepsItsFluidAboardAStationAndBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_882_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Tank deck";
            BlockPos[] put = {null};
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK, (space, deck) -> {
                put[0] = deck.above().immutable();
                for (int i = 0; i < 3; i++) {
                    space.setBlock(put[0].above(i), ModBlocks.STRAPPED_FUEL_TANK.get().defaultBlockState(), 3);
                }
                ((com.voidreclaimer.hull.StrappedTankBlockEntity) space.getBlockEntity(put[0])).handler().fill(
                        new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 10_000),
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            });
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + said);
            helper.assertTrue(level.getBlockState(put[0]).isAir(), "the tank stayed behind");
            helper.runAfterDelay(5, () -> {
                var down = com.voidreclaimer.station.StationAssembly.disassemble(StationRigs.anchorOf(level, name));
                helper.assertTrue(down == com.voidreclaimer.station.StationAssembly.Result.DISASSEMBLED, "setting it down said " + down);
                helper.runAfterDelay(5, () -> {
                    int pieces = 0, total = 0, joined = 0;
                    for (BlockPos at : BlockPos.betweenClosed(pos.offset(-10, -10, -10), pos.offset(10, 10, 10))) {
                        if (level.getBlockEntity(at) instanceof com.voidreclaimer.hull.StrappedTankBlockEntity tank) {
                            pieces++;
                            total += tank.share().getAmount();
                            joined = tank.row().pieces().size();
                        }
                    }
                    AeronauticsGameTests.clearArea(level.getServer(), level, pos);
                    helper.assertTrue(pieces == 3 && joined == 3 && total == 10_000, "set down: " + pieces + " pieces, " + joined + " in a row, with " + total);
                    helper.succeed();
                });
            });
        });
    }

    /** A room lifted aboard a station, and set down again, has the air it had, once each time: its two vents hand nothing on as they are lifted. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aRoomKeepsItsAirAboardAStationAndBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_987_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Air deck";
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK, (space, deck) -> {
                BlockPos room = deck.offset(0, 2, 0);
                AirlockRooms.shell(space, room, 2, 1, 1);
                for (int i = 0; i < 2; i++) {
                    AirVentGameTests.vent(space, room.east(i), net.minecraft.core.Direction.UP);
                    var saved = space.getBlockEntity(room.east(i)).saveWithoutMetadata(space.registryAccess());
                    saved.putInt("held_oxygen", 30 + i);
                    saved.putInt("held_carbon_dioxide", 7);
                    space.getBlockEntity(room.east(i)).loadWithComponents(saved, space.registryAccess());
                }
            });
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + said);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        var aboard = StationGameTests.heartOf(level, name, com.voidreclaimer.hull.air.AirVentBlockEntity.class);
                        helper.assertTrue(aboard != null && aboard.air().closed(), "aboard, its vent says " + (aboard == null ? "nothing: it isn't there" : AirVentGameTests.says(aboard)));
                        helper.assertTrue(AirVentGameTests.says(aboard).equals("closed 2: 61 + 14, 2"), "aboard, its vent says " + AirVentGameTests.says(aboard));
                    })
                    .thenExecute(() -> {
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-10, -10, -10), pos.offset(10, 10, 10))) {
                            helper.assertTrue(!(level.getBlockEntity(at) instanceof com.voidreclaimer.hull.air.AirVentBlockEntity), "a vent stayed behind at " + at.toShortString());
                        }
                        var down = com.voidreclaimer.station.StationAssembly.disassemble(StationRigs.anchorOf(level, name));
                        helper.assertTrue(down == com.voidreclaimer.station.StationAssembly.Result.DISASSEMBLED, "setting it down said " + down);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> {
                        java.util.List<String> said2 = new java.util.ArrayList<>();
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-10, -10, -10), pos.offset(10, 10, 10))) {
                            if (level.getBlockEntity(at) instanceof com.voidreclaimer.hull.air.AirVentBlockEntity vent) {
                                said2.add(AirVentGameTests.says(vent));
                            }
                        }
                        AeronauticsGameTests.clearArea(level.getServer(), level, pos);
                        helper.assertTrue(said2.equals(java.util.List.of("closed 2: 61 + 14, 2", "closed 2: 61 + 14, 2")), "set down, its vents say " + said2);
                    })
                    .thenSucceed();
        });
    }

    /** A closed room aboard a vessel keeps its air as the vessel docks and as it is let go: all of it, once, each vent its own share. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aRoomKeepsItsAirAsItsVesselDocksAndLeaves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_987_000, 200, 9_000), one = new BlockPos(0, 1, 6), two = one.south();
        TestAreas.inEntityTickingArea(helper, pos, 8, () -> {
            java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> vessel = new java.util.LinkedHashMap<>(DockFillGameTests.row(0, 3, 4, java.util.Map.of()));
            var hull = com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get().defaultBlockState();
            BlockPos.betweenClosedStream(one.offset(-1, -1, -1), two.offset(1, 1, 1)).map(BlockPos::immutable).filter(at -> !at.equals(one) && !at.equals(two)).forEach(at -> vessel.put(at, hull));
            var vent = com.voidreclaimer.registry.ModBlocks.AIR_VENT.get().defaultBlockState().setValue(com.voidreclaimer.hull.air.AirVentBlock.FACING, net.minecraft.core.Direction.UP);
            vessel.put(one, vent);
            vessel.put(two, vent);
            var rig = new DockFillGameTests.Rig(helper, pos, DockFillGameTests.station(1), vessel);
            helper.startSequence()
                    .thenWaitUntil(() -> assertAir(helper, rig, rig.blocks(0, vent.getBlock()), "assembled", "closed 2: 0 + 0, 2", 0, 0))
                    .thenExecute(() -> {
                        java.util.List<BlockPos> vents = rig.blocks(0, vent.getBlock());
                        int in = AirVentGameTests.fill(airVent(rig, vents.get(0)), com.voidreclaimer.hull.air.RoomGas.OXYGEN, 61)
                                + AirVentGameTests.fill(airVent(rig, vents.get(1)), com.voidreclaimer.hull.air.RoomGas.OXYGEN, 40);
                        helper.assertTrue(in == 101, in + " mB went in, not 101");
                    })
                    .thenWaitUntil(() -> assertAir(helper, rig, rig.blocks(0, vent.getBlock()), "filled", "closed 2: 101 + 0, 2", 40, 61))
                    .thenExecute(() -> rig.dock(DockFillGameTests.CLAMP))
                    // Longer than a vent's own look, so that each has worked its room out anew where it now is.
                    .thenIdle(120)
                    .thenWaitUntil(() -> assertAir(helper, rig, java.util.List.of(rig.at(one), rig.at(two)), "docked", "closed 2: 101 + 0, 2", 40, 61))
                    .thenExecute(() -> rig.release(DockFillGameTests.CLAMP))
                    .thenIdle(120)
                    .thenWaitUntil(() -> assertAir(helper, rig, rig.blocks(0, vent.getBlock()), "let go", "closed 2: 101 + 0, 2", 40, 61))
                    .thenExecute(rig::remove)
                    .thenSucceed();
        });
    }

    private static com.voidreclaimer.hull.air.AirVentBlockEntity airVent(DockFillGameTests.Rig rig, BlockPos at) {
        return rig.space.getBlockEntity(at) instanceof com.voidreclaimer.hull.air.AirVentBlockEntity vent ? vent : null;
    }

    /** Each of a room's vents says {@code wanted}, and they hold {@code shares} of its oxygen, the smallest first. */
    private static void assertAir(GameTestHelper helper, DockFillGameTests.Rig rig, java.util.List<BlockPos> at, String when, String wanted, int... shares) {
        var vents = at.stream().map(pos -> airVent(rig, pos)).toList();
        String says = vents.stream().map(vent -> vent == null ? "no vent" : AirVentGameTests.says(vent)).toList().toString();
        helper.assertTrue(vents.size() == 2 && vents.stream().allMatch(vent -> vent != null && AirVentGameTests.says(vent).equals(wanted)), when + ", its vents say " + says);
        int[] held = vents.stream().mapToInt(vent -> vent.held(com.voidreclaimer.hull.air.RoomGas.OXYGEN)).sorted().toArray();
        helper.assertTrue(java.util.Arrays.equals(held, shares), when + ", its vents hold " + java.util.Arrays.toString(held));
    }

    /** A vent lifted aboard a station takes its air along and hands none to a vent it leaves behind, which would have it twice. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aVentLiftedAboardLeavesNoAirBehind(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_987_000, 200, 6_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Lone vent deck";
            BlockPos left = pos.offset(3, 3, 0);
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK, (space, deck) -> {
                space.setBlock(left.below(), Blocks.STONE.defaultBlockState(), 3);
                AirVentGameTests.vent(space, left, net.minecraft.core.Direction.UP);
                var vent = AirVentGameTests.vent(space, deck.above(), net.minecraft.core.Direction.UP);
                var saved = vent.saveWithoutMetadata(space.registryAccess());
                saved.putInt("held_oxygen", 30);
                vent.loadWithComponents(saved, space.registryAccess());
            });
            var behind = level.getBlockEntity(left) instanceof com.voidreclaimer.hull.air.AirVentBlockEntity vent ? vent : null;
            var aboard = StationGameTests.heartOf(level, name, com.voidreclaimer.hull.air.AirVentBlockEntity.class);
            String held = (aboard == null ? "none" : aboard.held(com.voidreclaimer.hull.air.RoomGas.OXYGEN)) + " aboard, "
                    + (behind == null ? "none" : behind.held(com.voidreclaimer.hull.air.RoomGas.OXYGEN)) + " left behind";
            StationRigs.remove(level.getServer(), level, pos, name);
            AeronauticsGameTests.clearArea(level.getServer(), level, pos);
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED && held.equals("30 aboard, 0 left behind"), "assembly said " + said + ", with " + held);
            helper.succeed();
        });
    }

    /** Aboard a station and set down again, a carved block has every piece it had, and still shines. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCarvedBlockKeepsItsPiecesAboardAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_770_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Carved deck";
            var carving = CarvedBlockGameTests.stoneAndALog().with(i -> i == 100, Blocks.GLOWSTONE.defaultBlockState());
            BlockPos[] put = {null};
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK, (space, deck) -> {
                put[0] = deck.above().immutable();
                CarvedBlockGameTests.put(space, put[0], carving);
            });
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + said);
            helper.assertTrue(level.getBlockState(put[0]).isAir(), "the carved block stayed behind");
            helper.runAfterDelay(5, () -> {
                String aboard = "none aboard";
                for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
                    if (!ship.isRemoved() && name.equals(ship.getName())) {
                        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(level, ship)) {
                            if (level.getBlockEntity(p) instanceof com.voidreclaimer.hull.CarvedBlockEntity carved) {
                                aboard = carving.equals(carved.carving()) + " " + level.getBlockState(p).getLightEmission(level, p);
                            }
                        }
                    }
                }
                StationRigs.remove(level.getServer(), level, pos, name);
                helper.assertTrue("true 15".equals(aboard), "aboard, its pieces are as they were, and its light is: " + aboard);
                helper.succeed();
            });
        });
    }

    /**
     * What goes by the way you look goes by it as the ship lies: with the station turned a quarter, a look north in the world is a look east
     * aboard, so a carver's row across the deck runs north and south there, and a plate reshaped to a slope rises east.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLookAboardATurnedStationIsTheStationsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_778_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Turned deck";
            var plate = ModBlocks.HULL.get("hull_plating").block().get();
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK,
                    (space, deck) -> space.setBlock(deck.above(), plate.defaultBlockState(), 3));
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + said);
            var ship = com.voidreclaimer.ship.Ships.shipAt(level, StationRigs.anchorOf(level, name).getBlockPos());
            RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
            helper.runAfterDelay(5, () -> {
                BlockPos aboard = null;
                for (BlockPos p : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
                    aboard = level.getBlockState(p).is(plate) ? p.immutable() : aboard;
                }
                var aim = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(aboard).add(0.1, 1, 0.1), Direction.UP, aboard, false);
                var eye = ship.logicalPose().transformPosition(aim.getLocation());
                var player = com.voidreclaimer.gametest.TestPlayers.survivalInDeepSpace(helper, eye.x, eye.y, eye.z + 2);
                player.setYRot(180);
                player.setYHeadRot(180);
                var row = com.voidreclaimer.hull.Carver.cut(player, aim, com.voidreclaimer.hull.CarveBrush.ROW);
                String runs = "x " + row.places().stream().map(piece -> piece % 4).distinct().count();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(plate));
                boolean reshaped = com.voidreclaimer.hull.Reshape.at(player, aim, com.voidreclaimer.hull.PlateShape.SLOPE);
                BlockState now = level.getBlockState(aboard);
                Direction rises = reshaped ? now.getValue(com.voidreclaimer.hull.ShapedBlock.FACING) : null;
                Direction worldLook = player.getDirection();
                player.discard();
                StationRigs.remove(level.getServer(), level, pos, name);
                helper.assertTrue(worldLook == Direction.NORTH && rises == Direction.EAST, "looking " + worldLook + " in the world, the slope rises " + rises + " aboard");
                helper.assertTrue(row.places().cardinality() == 4 && "x 1".equals(runs), "the row of " + row.places() + " takes this many places across: " + runs);
                helper.succeed();
            });
        });
    }

    /** The light a frame's cover gives is kept by the chunk it stands in: aboard a station that is another chunk, and set down another again. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCoverFrameShinesAboardAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_765_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            var level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            String name = "Shining frame";
            var said = StationRigs.anchorStation(level.getServer(), level, pos, name, StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), ModBlocks.COVER_FRAMES.get("cover_frame").block().get().defaultBlockState(), 3);
                glowing(space.getBlockEntity(deck.above()));
            });
            helper.assertTrue(said == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + said);
            helper.runAfterDelay(5, () -> {
                int light = -1;
                for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
                    if (!ship.isRemoved() && name.equals(ship.getName())) {
                        for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(level, ship)) {
                            if (level.getBlockEntity(p) instanceof com.voidreclaimer.hull.CoverFrameBlockEntity) {
                                light = level.getBlockState(p).getLightEmission(level, p);
                            }
                        }
                    }
                }
                StationRigs.remove(level.getServer(), level, pos, name);
                helper.assertTrue(light == 15, "aboard, a frame in glowstone gives light " + light + " (-1: no frame aboard)");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSpinnerKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(938_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("spinner", () -> ModBlocks.SPINNER.get().defaultBlockState(),
                        entity -> ((com.voidreclaimer.machine.HoldsItems) entity).inventory().setStackInSlot(0, new ItemStack(Items.IRON_NUGGET, 5)))
                        .skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aVanillaChestKeepsEveryItemOnceThroughEveryRemoval(GameTestHelper helper) {
        BlockPos pos = new BlockPos(939_000, 200, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> RemovalPaths.run(helper, pos,
                Subject.of("chest", () -> Blocks.CHEST.defaultBlockState(), entity -> {
                    ((Container) entity).setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
                    ((Container) entity).setItem(13, new ItemStack(Items.REDSTONE, 9));
                }).skip(Path.SALVAGE, NOT_SALVAGEABLE)));
    }

    /**
     * A chest a body breaks aboard a station: its block sits in the station's plot, and Sable moves an item spawned there out to the world
     * with the station's speed. What the chest held must come out as its loot does, in the middle of where it stood and at the speed the
     * loot leaves with (zero-g-contents-at-rest's review: stilled after Sable's move, the plot's cube never held it and it was tossed).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aChestABodyBreaksAboardAStationLeavesWhatItHeldAtRest(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(940_000, 200, 3_000);
        String name = "Removal aboard " + anchor.getX();
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            net.minecraft.server.level.ServerLevel level = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
            net.minecraft.server.MinecraftServer server = level.getServer();
            var result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
                space.setBlock(deck.above(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(deck.above(), Blocks.CHEST.defaultBlockState(), 3);
                Container chest = (Container) space.getBlockEntity(deck.above());
                chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
                chest.setItem(13, new ItemStack(Items.REDSTONE, 9));
            });
            helper.assertTrue(result == com.voidreclaimer.station.StationAssembly.Result.ASSEMBLED, "assembly said " + result);
            helper.runAfterDelay(5, () -> {
                java.util.List<net.minecraft.world.entity.item.ItemEntity> found = new java.util.ArrayList<>();
                net.minecraft.server.level.ServerPlayer player = null;
                try {
                    dev.ryanhcode.sable.sublevel.ServerSubLevel station = null;
                    for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
                        if (!ship.isRemoved() && name.equals(ship.getName())) {
                            station = (dev.ryanhcode.sable.sublevel.ServerSubLevel) ship;
                        }
                    }
                    helper.assertTrue(station != null, "no station named " + name);
                    BlockPos plotChest = null;
                    for (BlockPos p : com.voidreclaimer.ship.Ships.blocksOf(level, station)) {
                        if (level.getBlockState(p).is(Blocks.CHEST)) {
                            plotChest = p.immutable();
                        }
                    }
                    helper.assertTrue(plotChest != null, "no chest aboard " + name);
                    Vec3 world = station.logicalPose().transformPosition(Vec3.atCenterOf(plotChest));
                    player = com.voidreclaimer.gametest.TestPlayers.survivalInDeepSpace(helper, world.x, world.y + 2.0, world.z);
                    player.getInventory().clearContent();
                    com.voidreclaimer.gametest.TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.TOOL, 0,
                            new ItemStack(com.voidreclaimer.registry.ModItems.MATTER_HARVESTER.get()));
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.gameMode.destroyBlock(plotChest);
                    helper.assertTrue(!level.getBlockState(plotChest).is(Blocks.CHEST), "the chest aboard is still there");
                    for (Vec3 at : java.util.List.of(world, Vec3.atCenterOf(plotChest))) {
                        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(12.0))) {
                            if (!found.contains(item)) {
                                found.add(item);
                            }
                        }
                    }
                    net.minecraft.world.entity.item.ItemEntity loot = found.stream().filter(item -> item.getItem().is(Items.CHEST)).findFirst().orElse(null);
                    helper.assertTrue(loot != null, "the chest's own item did not drop: " + found);
                    int gold = 0, redstone = 0;
                    java.util.List<String> tossed = new java.util.ArrayList<>();
                    for (var item : found) {
                        gold += item.getItem().is(Items.GOLD_INGOT) ? item.getItem().getCount() : 0;
                        redstone += item.getItem().is(Items.REDSTONE) ? item.getItem().getCount() : 0;
                        if (item.getDeltaMovement().distanceToSqr(loot.getDeltaMovement()) > 1.0E-12
                                || item.getBoundingBox().getCenter().distanceTo(loot.getBoundingBox().getCenter()) > 1.0E-6) {
                            tossed.add(item.getItem() + " moving " + item.getDeltaMovement() + " at " + item.position());
                        }
                    }
                    helper.assertTrue(gold == 4 && redstone == 9, "the chest held 4 gold and 9 redstone, found " + gold + " and " + redstone);
                    helper.assertTrue(tossed.isEmpty(), "what the chest held did not leave as its loot did (" + loot.getDeltaMovement() + " at "
                            + loot.position() + "): " + tossed);
                } finally {
                    found.forEach(net.minecraft.world.entity.Entity::discard);
                    if (player != null) {
                        com.voidreclaimer.gametest.TestPlayers.remove(player);
                    }
                    StationRigs.remove(server, level, anchor, name);
                }
                helper.succeed();
            });
        });
    }
}
