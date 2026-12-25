package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.AirlockRoom;
import com.voidreclaimer.hull.IrisHatchBlock;
import com.voidreclaimer.hull.tube.TubeBlock;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePort;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Station tubes: a click sets a whole part down or nothing, parts join end to end, and a tube is a closed room. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class TubeGameTests {
    private static ItemStack pieces(TubeKind kind, int width, int count) {
        return new ItemStack(ModItems.TUBES.get(ModBlocks.tube(kind, width)).get(), count);
    }

    private static void click(ServerPlayer player, BlockPos on, Direction face, Vec3 off) {
        Vec3 at = Vec3.atCenterOf(on).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)).add(off);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at, face, on, false));
    }

    private static long count(ServerLevel level, BlockPos about, Block block) {
        return BlockPos.betweenClosedStream(about.offset(-9, -9, -9), about.offset(9, 9, 9)).filter(pos -> level.getBlockState(pos).is(block)).count();
    }

    private static void clear(ServerLevel level, BlockPos about) {
        BlockPos.betweenClosed(about.offset(-9, -9, -9), about.offset(9, 9, 9)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    /**
     * Seven pieces set nothing down where eight are needed, and stay; eight make a ring round one open block. A second click on it makes it longer,
     * a block in the way stops the next, and a piece broken out is mended for one.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aClickSetsDownAWholePartOrNothing(GameTestHelper helper) {
        BlockPos wall = new BlockPos(1_881_000, 80, 0);
        TestAreas.inLoadedArea(helper, wall, 9, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wall.getX() + 0.5, wall.getY() + 0.5, wall.getZ() - 4.5);
            Block section = ModBlocks.TUBES.get("tube_section").get();
            try {
                clear(level, wall);
                level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, pieces(TubeKind.SECTION, 3, 7));
                click(player, wall, Direction.EAST, Vec3.ZERO);
                helper.assertTrue(count(level, wall, section) == 0 && player.getMainHandItem().getCount() == 7, "seven pieces set down " + count(level, wall, section));
                player.setItemInHand(InteractionHand.MAIN_HAND, pieces(TubeKind.SECTION, 3, 7));
                player.getInventory().setItem(20, pieces(TubeKind.SECTION, 3, 20));
                click(player, wall, Direction.EAST, Vec3.ZERO);
                helper.assertTrue(count(level, wall, section) == 8 && player.getInventory().countItem(section.asItem()) == 19,
                        "a part is " + count(level, wall, section) + " blocks and leaves " + player.getInventory().countItem(section.asItem()) + " of 27 pieces");
                helper.assertTrue(level.getBlockState(wall.east()).isAir() && level.getBlockState(wall.east().above()).is(section), "it is not a ring round the block before the wall");
                BlockPos top = wall.east().above();
                player.setItemInHand(InteractionHand.MAIN_HAND, pieces(TubeKind.SECTION, 3, 1));
                click(player, top, Direction.EAST, Vec3.ZERO);
                helper.assertTrue(level.getBlockState(top.east()).is(section) && count(level, wall, section) == 16, "a click on the open end did not make it longer");
                level.setBlock(top.east(2), Blocks.STONE.defaultBlockState(), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, pieces(TubeKind.SECTION, 3, 9));
                player.getInventory().setItem(20, ItemStack.EMPTY);
                click(player, top.east(), Direction.UP, new Vec3(0.3, 0, 0));
                helper.assertTrue(count(level, wall, section) == 16 && player.getMainHandItem().getCount() == 9, "a part was set down round a stone in its way");
                level.setBlock(top.east(), Blocks.AIR.defaultBlockState(), 3);
                click(player, top.east().south(), Direction.UP, Vec3.ZERO);
                helper.assertTrue(level.getBlockState(top.east()).is(section) && player.getMainHandItem().getCount() == 8, "a piece broken out was not mended for one: " + player.getMainHandItem());
                helper.assertTrue(Block.getDrops(level.getBlockState(top), level, top, null).stream().allMatch(stack -> stack.is(section.asItem()) && stack.getCount() == 1), "a piece does not drop itself");
                helper.succeed();
            } finally {
                clear(level, wall);
            }
        });
    }

    /** A claim that refuses a part set down from the hand and the rest of the inventory leaves all its pieces where they were; allowed, it takes eight, five of them from there. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRefusedTubeTakesNoPieces(GameTestHelper helper) {
        BlockPos wall = new BlockPos(1_885_000, 80, 0);
        TestAreas.inLoadedArea(helper, wall, 9, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wall.getX() + 0.5, wall.getY() + 0.5, wall.getZ() - 4.5);
            Block section = ModBlocks.TUBES.get("tube_section").get();
            List<BlockPos> refused = BlockPos.betweenClosedStream(wall.offset(-3, -3, -3), wall.offset(3, 3, 3)).map(BlockPos::immutable).toList();
            try {
                clear(level, wall);
                level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, pieces(TubeKind.SECTION, 3, 3));
                player.getInventory().setItem(20, pieces(TubeKind.SECTION, 3, 20));
                TestEventListeners.REFUSED_PLACES.addAll(refused);
                click(player, wall, Direction.EAST, Vec3.ZERO);
                TestEventListeners.REFUSED_PLACES.removeAll(refused);
                helper.assertTrue(count(level, wall, section) == 0, "a refused part stands: " + count(level, wall, section));
                helper.assertTrue(player.getMainHandItem().getCount() == 3 && player.getInventory().getItem(20).getCount() == 20,
                        "a refused part left " + player.getMainHandItem() + " in the hand and " + player.getInventory().getItem(20));
                click(player, wall, Direction.EAST, Vec3.ZERO);
                helper.assertTrue(count(level, wall, section) == 8 && player.getMainHandItem().isEmpty() && player.getInventory().getItem(20).getCount() == 15,
                        "an allowed part is " + count(level, wall, section) + " blocks and left " + player.getMainHandItem() + " in the hand and " + player.getInventory().getItem(20));
                helper.succeed();
            } finally {
                TestEventListeners.REFUSED_PLACES.removeAll(refused);
                clear(level, wall);
            }
        });
    }

    /** A narrow tube with a bend, its slanting run and the bend back, an Iris Hatch in each end, is a room with two ways out: an airlock; a piece less and it is none. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBentTubeIsAnAirlocksRoom(GameTestHelper helper) {
        BlockPos wall = new BlockPos(1_883_000, 80, 0);
        TestAreas.inLoadedArea(helper, wall, 14, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, wall.getX() - 5.5, wall.getY() + 0.5, wall.getZ() + 0.5);
            try {
                clear(level, wall);
                level.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                BlockPos on = wall;
                Direction face = Direction.EAST;
                Vec3 south = new Vec3(0, 0, 0.4);
                TubePort end = null;
                for (TubeKind kind : List.of(TubeKind.SECTION, TubeKind.SECTION, TubeKind.BEND, TubeKind.SECTION, TubeKind.BEND, TubeKind.SECTION)) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, pieces(kind, 3, 64));
                    if (end == null) {
                        click(player, on, face, south);
                    } else if (kind == TubeKind.BEND && end.step() == null) {
                        // A bend goes to the side of the tube that is clicked.
                        click(player, end.pos().relative(end.way(), -1).south(), Direction.SOUTH, Vec3.ZERO);
                    } else {
                        // The wall over the last block of the way through, clicked on its far side, toward the turn.
                        click(player, end.pos().relative(end.way(), -1).above(), Direction.UP, south.add(Vec3.atLowerCornerOf(end.way().getNormal()).scale(0.05)));
                    }
                    TubePort before = end;
                    BlockPos first = before == null ? wall.east() : before.pos();
                    BlockState state = level.getBlockState(first.above());
                    helper.assertTrue(state.getBlock() instanceof TubeBlock, "no " + kind + " at " + first.above() + ": " + state);
                    TubeBlock tube = (TubeBlock) state.getBlock();
                    BlockPos from = first;
                    end = tube.ports(first.above(), state).stream().filter(port -> before == null ? port.way() == Direction.EAST : !port.equals(before.mate())).findFirst().orElseThrow();
                    helper.assertTrue(tube.part().kind() == kind || kind == TubeKind.BEND && tube.part().kind() == TubeKind.LONG_BEND || kind == TubeKind.SECTION && tube.part().kind() == TubeKind.DIAGONAL,
                            kind + " set down " + tube.part().kind() + " at " + from);
                }
                helper.assertTrue(end.way() == Direction.SOUTH && end.step() == null, "a quarter turn toward south ends going " + end);
                BlockState iris = ModBlocks.IRIS_HATCH.get().defaultBlockState();
                level.setBlock(wall.east(), iris.setValue(IrisHatchBlock.AXIS, Direction.Axis.X), 3);
                level.setBlock(end.pos().relative(end.way(), -1), iris.setValue(IrisHatchBlock.AXIS, Direction.Axis.Z), 3);
                AirlockRoom.Found room = AirlockRoom.around(level, wall.east(2));
                helper.assertTrue(room.isAirlock(), "a tube with a hatch at each end is " + room);
                level.setBlock(wall.east(2).above(), Blocks.AIR.defaultBlockState(), 3);
                helper.assertFalse(AirlockRoom.around(level, wall.east(2)).closed(), "a tube with a piece out is closed");
                helper.succeed();
            } finally {
                clear(level, wall);
            }
        });
    }
}
