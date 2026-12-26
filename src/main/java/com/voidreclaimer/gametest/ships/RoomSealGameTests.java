package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.AirlockRoom;
import com.voidreclaimer.hull.HullDoors;
import com.voidreclaimer.hull.HullHatchBlock;
import com.voidreclaimer.hull.MovingDoor;
import com.voidreclaimer.hull.SlidingHatchBlock;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.relic.WreckDoorBlock;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What closes a room, and who is told when a door moves (room-air-seal): the tags {@code airtight} and {@code never_airtight}, {@code DoorMovedEvent} and {@code #c:carbon_dioxide}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RoomSealGameTests {
    private RoomSealGameTests() {}

    /**
     * A block a pack calls airtight closes a room though nothing of it is solid; one it calls never airtight leaves the room open though it is a
     * whole cube and called airtight too, and so does a door of ours. The test pack tags cobweb the first way, dried kelp both, the Hangar Door the second.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPackSaysWhatClosesARoom(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1_923_000, 80, 0);
        TestAreas.inLoadedArea(helper, floor, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AirlockRooms.shell(level, floor, 2, 2, 2);
            BlockPos hole = floor.offset(1, 2, 1);
            List<String> found = new ArrayList<>();
            for (Block block : List.of(ModBlocks.HULL_LAMP.get(), Blocks.AIR, Blocks.COBWEB, Blocks.DRIED_KELP_BLOCK, ModBlocks.SLIDING_HATCH.get(), ModBlocks.HANGAR_DOOR.get())) {
                BlockState state = block.defaultBlockState();
                state = state.hasProperty(SlidingHatchBlock.AXIS) ? state.setValue(SlidingHatchBlock.AXIS, Direction.Axis.Y) : state;
                level.setBlock(hole, state, 2);
                AirlockRoom.Found room = AirlockRoom.around(level, floor, 100);
                found.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + (room.closed() ? " closed " + room.ways().size() : " open"));
            }
            AirlockRooms.clear(level, floor);
            helper.assertTrue(found.equals(List.of("hull_lamp closed 0", "air open", "cobweb closed 0", "dried_kelp_block open", "sliding_hatch closed 1", "hangar_door open")),
                    "with each block in the roof the room is " + found);
            helper.succeed();
        });
    }

    /**
     * A look reads each block in its own chunk, and stops at one that is not loaded without loading it: a room over the corner of four chunks
     * is closed and is open with a block out in the farthest one, and what goes on into a chunk that isn't loaded is not known.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLookReadsEveryChunkOfARoomAndLoadsNone(GameTestHelper helper) {
        BlockPos corner = new BlockPos(-1_927_008, 80, -32);
        TestAreas.inLoadedArea(helper, corner, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos floor = corner.offset(-2, 0, -2);
            AirlockRooms.shell(level, floor, 4, 2, 4);
            boolean closed = AirlockRoom.around(level, floor).closed();
            level.setBlock(floor.offset(4, 0, 3), Blocks.AIR.defaultBlockState(), 2);
            AirlockRoom.Found holed = AirlockRoom.around(level, floor);
            AirlockRooms.clear(level, floor);

            BlockPos edge = corner;
            while (level.isLoaded(edge.east())) {
                edge = edge.east();
            }
            // Nothing is built there: a block set beside the edge can load the chunk past it.
            AirlockRoom.Found past = AirlockRoom.around(level, edge);
            boolean loaded = level.isLoaded(edge.east());
            helper.assertTrue(closed, "a room over the corner of four chunks is open");
            helper.assertTrue(holed.loaded() && !holed.closed(), "with a block out in the farthest chunk the room is " + holed);
            helper.assertTrue(!past.loaded() && !past.closed() && !loaded, "space that goes on into a chunk not loaded is " + past + ", and that chunk is loaded after: " + loaded);
            helper.succeed();
        });
    }

    /**
     * Every door of ours tells addons once a move, after all of it has changed: worked by a hand, by redstone, by a script, or partway. One worked
     * to where it already stands, or a block set into a door that is open, tells nothing; a door that shuts as a block of it is taken out does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDoorThatMovesIsTold(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_924_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1, at.getZ() + 2.5);
            BlockPos door = at.west(6);
            BlockPos hatch = at.west(4);
            BlockPos slide = at.west(2);
            BlockPos iris = at.east(2);
            BlockPos hangar = at.east(4);
            BlockPos wreck = at.east(6);
            List<BlockPos> places = List.of(door, hatch, slide, iris, hangar, wreck);
            try {
                places.forEach(pos -> TestEventListeners.DOORS_TOLD.put(pos, new CopyOnWriteArrayList<>()));
                level.setBlock(door.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                AirlockRooms.door(level, door);
                click(level, player, door.above());
                expect(helper, door, "a door clicked at its head", "0.0>1.0 of 2 on world after");
                HullDoors.setOpen(level, door, true);
                expect(helper, door, "a door opened that stands open");
                HullDoors.setOpen(level, door, false);
                expect(helper, door, "a door shut by a script", "1.0>0.0 of 2 on world after");
                level.setBlock(door.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                expect(helper, door, "a door with a signal", "0.0>1.0 of 2 on world after");
                level.setBlock(door.north(), Blocks.AIR.defaultBlockState(), 3);
                expect(helper, door, "a door whose signal went", "1.0>0.0 of 2 on world after");

                level.setBlock(hatch, ModBlocks.HULL_HATCH.get().defaultBlockState().setValue(HullHatchBlock.SIDE, Direction.DOWN), 3);
                click(level, player, hatch);
                HullDoors.setOpen(level, hatch, false);
                level.setBlock(hatch.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                expect(helper, hatch, "a hatch worked by hand, script and signal", "0.0>1.0 of 1 on world after", "1.0>0.0 of 1 on world after", "0.0>1.0 of 1 on world after");

                BlockState sliding = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z).setValue(SlidingHatchBlock.SLIDE, Direction.UP);
                level.setBlock(slide, sliding, 3);
                level.setBlock(slide.above(), sliding, 3);
                expect(helper, slide, "a door set down");
                MovingDoor.SLIDING.setOpenness(level, slide, 0.5f, null);
                click(level, player, slide);
                click(level, player, slide);
                expect(helper, slide, "a Sliding Hatch sent partway, shut and opened", "0.0>0.5 of 2 on world", "0.5>0.0 of 2 on world after", "0.0>1.0 of 2 on world after");
                level.setBlock(slide.above(2), sliding, 3);
                sliding.getBlock().setPlacedBy(level, slide.above(2), sliding, player, ItemStack.EMPTY);
                expect(helper, slide, "a block set into an open door");
                level.setBlock(slide.above(2), Blocks.AIR.defaultBlockState(), 3);
                expect(helper, slide, "a block taken out of an open door of three");
                level.setBlock(slide.above(), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(!HullDoors.isOpen(level, slide), "what is left of the door, one block, stays open");
                expect(helper, slide, "an open door of two with one taken out", "1.0>0.0 of 1 on world after");
                BlockState powered = sliding.setValue(SlidingHatchBlock.POWERED, true);
                level.setBlock(slide.above(), powered, 2 | 16);
                powered.getBlock().setPlacedBy(level, slide.above(), powered, player, ItemStack.EMPTY);
                expect(helper, slide, "a block with a signal set into a shut door", "0.0>1.0 of 2 on world after");

                level.setBlock(iris, ModBlocks.IRIS_HATCH.get().defaultBlockState(), 3);
                click(level, player, iris);
                expect(helper, iris, "an Iris Hatch", "0.0>1.0 of 1 on world after");
                level.setBlock(hangar, ModBlocks.HANGAR_DOOR.get().defaultBlockState(), 3);
                click(level, player, hangar);
                expect(helper, hangar, "a Hangar Door", "0.0>1.0 of 1 on world after");

                BlockState sealed = ModBlocks.WRECK_DOOR.get().defaultBlockState().setValue(WreckDoorBlock.FACING, Direction.NORTH);
                level.setBlock(wreck, sealed, 3);
                level.setBlock(wreck.above(), sealed, 3);
                click(level, player, wreck);
                expect(helper, wreck, "a wreck's Sealed Door", "0.0>1.0 of 2 on world after");
            } finally {
                places.forEach(TestEventListeners.DOORS_TOLD::remove);
                TestPlayers.remove(player);
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(-8, -2, -2), at.offset(8, 4, 2))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            helper.succeed();
        });
    }

    /** A listener that shuts a door again inside the event that it opened leaves both halves shut and hears two moves, however the door was opened. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDoorShutAgainByItsListenerIsWhole(GameTestHelper helper) {
        BlockPos foot = new BlockPos(1_924_100, 80, 0);
        TestAreas.inLoadedArea(helper, foot, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, foot.getX() + 0.5, foot.getY(), foot.getZ() + 2.5);
            try {
                level.setBlock(foot.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                AirlockRooms.door(level, foot);
                TestEventListeners.DOORS_TOLD.put(foot, new CopyOnWriteArrayList<>());
                TestEventListeners.DOORS_SHUT_AGAIN.add(foot);
                java.util.Map<String, Runnable> ways = new java.util.LinkedHashMap<>();
                ways.put("clicked at its foot", () -> click(level, player, foot));
                ways.put("clicked at its head", () -> click(level, player, foot.above()));
                ways.put("given a signal at its foot", () -> level.setBlock(foot.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
                ways.put("let go", () -> level.setBlock(foot.north(), Blocks.AIR.defaultBlockState(), 3));
                ways.put("given a signal at its head", () -> level.setBlock(foot.above().north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3));
                ways.forEach((way, open) -> {
                    open.run();
                    List<String> told = List.copyOf(TestEventListeners.DOORS_TOLD.get(foot));
                    TestEventListeners.DOORS_TOLD.get(foot).clear();
                    boolean low = level.getBlockState(foot).getValue(DoorBlock.OPEN);
                    boolean high = level.getBlockState(foot.above()).getValue(DoorBlock.OPEN);
                    List<String> want = way.equals("let go") ? List.of() : List.of("0.0>1.0 of 2 on world after", "1.0>0.0 of 2 on world after");
                    helper.assertTrue(!low && !high && told.equals(want), "a door " + way + " and shut again has its foot open " + low + ", its head open " + high
                            + " and told " + told.size() + " moves: " + told.subList(0, Math.min(3, told.size())));
                });
            } finally {
                TestEventListeners.DOORS_SHUT_AGAIN.remove(foot);
                TestEventListeners.DOORS_TOLD.remove(foot);
                TestPlayers.remove(player);
                for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-1, -1, -1), foot.offset(1, 2, 1))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            helper.succeed();
        });
    }

    /** Aboard a vessel under way a door tells its vessel; an open door taken up with the vessel, block by block, tells nothing where it stood. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoorAboardAMovingVesselTellsItsVessel(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_925_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos slide = at.east().above();
            BlockState sliding = ModBlocks.SLIDING_HATCH.get().defaultBlockState().setValue(SlidingHatchBlock.AXIS, Direction.Axis.Z).setValue(SlidingHatchBlock.SLIDE, Direction.UP);
            level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            level.setBlock(at.east(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
            AirlockRooms.door(level, at.above());
            level.setBlock(slide, sliding, 2);
            level.setBlock(slide.above(), sliding, 2);
            HullDoors.setOpen(level, slide, true);
            List<BlockPos> stood = List.of(slide, slide.above(), at.above());
            stood.forEach(pos -> TestEventListeners.DOORS_TOLD.put(pos, new CopyOnWriteArrayList<>()));
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, level, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, at, gathered.blocks(), gathered.boundingBox());
            List<String> left = stood.stream().map(TestEventListeners.DOORS_TOLD::remove).flatMap(List::stream).toList();
            helper.assertTrue(ship != null, "the vessel was not made");
            double from = at.getX() + 1;
            // A vessel made this tick does not take a speed yet.
            helper.runAfterDelay(5, () -> ShipSpeed.set(ship, new Vec3(10, 0, 0)));
            helper.runAfterDelay(15, () -> {
                List<BlockPos> tracked = new ArrayList<>();
                try {
                    helper.assertTrue(left.isEmpty(), "taking the vessel up told of its doors: " + left);
                    helper.assertTrue(ship.logicalPose().position().x() > from + 2, "the vessel does not move: from x " + from + " to " + ship.logicalPose().position().x());
                    BlockPos foot = null;
                    BlockPos low = null;
                    for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
                        BlockState state = level.getBlockState(pos);
                        if (state.is(ModBlocks.PRESSURE_DOOR.get()) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                            foot = pos.immutable();
                        } else if (state.is(ModBlocks.SLIDING_HATCH.get()) && (low == null || pos.getY() < low.getY())) {
                            low = pos.immutable();
                        }
                    }
                    helper.assertTrue(foot != null && low != null, "the vessel lacks a door: " + foot + ", " + low);
                    tracked.addAll(List.of(foot, low));
                    tracked.forEach(pos -> TestEventListeners.DOORS_TOLD.put(pos, new CopyOnWriteArrayList<>()));
                    HullDoors.setOpen(level, foot, true);
                    expect(helper, foot, "a door aboard", "0.0>1.0 of 2 on " + ship.getUniqueId() + " after");
                    HullDoors.setOpen(level, low, false);
                    expect(helper, low, "a Sliding Hatch aboard", "1.0>0.0 of 2 on " + ship.getUniqueId() + " after");
                } finally {
                    tracked.forEach(TestEventListeners.DOORS_TOLD::remove);
                    SubLevelContainer.getContainer(level).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                helper.succeed();
            });
        });
    }

    /** TFMG's carbon dioxide is found under the shared name. */
    @GameTest(template = "empty")
    public static void carbonDioxideHasItsSharedName(GameTestHelper helper) {
        var fluid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.fromNamespaceAndPath("tfmg", "carbon_dioxide"));
        helper.assertTrue(fluid.isPresent(), "TFMG has no tfmg:carbon_dioxide");
        helper.assertTrue(fluid.get().defaultFluidState().is(ModTags.C_CARBON_DIOXIDE), "tfmg:carbon_dioxide is not in #c:carbon_dioxide");
        helper.succeed();
    }

    private static void click(ServerLevel level, ServerPlayer player, BlockPos pos) {
        // From the south: inside a wreck's door that faces north.
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
    }

    /** What was told at {@code pos} since the last look. */
    private static void expect(GameTestHelper helper, BlockPos pos, String what, String... lines) {
        List<String> told = TestEventListeners.DOORS_TOLD.get(pos);
        List<String> heard = List.copyOf(told);
        told.clear();
        helper.assertTrue(heard.equals(List.of(lines)), what + " told " + heard + ", not " + List.of(lines));
    }
}
