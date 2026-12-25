package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.TableBlock;
import com.voidreclaimer.hull.TableBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The pieces that make a cabin lived in: what a hand does with each, and what comes back. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class LivedInGameTests {
    /** A click with {@code stack} in hand on the middle of the {@code face} of the block at {@code at}. */
    private static void use(ServerPlayer player, BlockPos at, Direction face, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 where = Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.45));
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, face, at, false));
    }

    private static void clear(ServerLevel level, BlockPos middle) {
        BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2)).forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(4)).forEach(ItemEntity::discard);
    }

    private static int lying(ServerLevel level, BlockPos near, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(4)).stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    /** One of what is in hand goes on the table's top, for the hand that laid it and the save; the next is refused, an empty hand takes it back, and a broken table drops it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTableHoldsOneItemAndGivesItBack(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_636_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            level.setBlock(at, ModBlocks.TABLE.get().defaultBlockState(), 3);
            TableBlockEntity table = (TableBlockEntity) level.getBlockEntity(at);
            player.setYRot(90);
            use(player, at, Direction.NORTH, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(table.item().isEmpty(), "an item used on the table's side went on it");
            use(player, at, Direction.UP, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(table.item().is(Items.EMERALD) && table.item().getCount() == 1 && player.getMainHandItem().getCount() == 2,
                    "of 3 emeralds the table has " + table.item() + " and the hand " + player.getMainHandItem());
            helper.assertTrue(table.turn() == 2, "laid down by someone who looks west it lies turned " + table.turn() + " eighths");
            use(player, at, Direction.UP, new ItemStack(Items.STONE, 2));
            helper.assertTrue(table.item().is(Items.EMERALD) && player.getMainHandItem().getCount() == 2 && level.getBlockState(at.above()).isAir(), "a full table took a stone, or it went on top");

            TableBlockEntity again = new TableBlockEntity(at, level.getBlockState(at));
            again.loadCustomOnly(table.saveCustomOnly(level.registryAccess()), level.registryAccess());
            helper.assertTrue(again.item().is(Items.EMERALD) && again.turn() == 2, "saved and loaded, the table has " + again.item() + " turned " + again.turn());

            player.getInventory().clearContent();
            use(player, at, Direction.UP, ItemStack.EMPTY);
            helper.assertTrue(table.item().isEmpty() && player.getInventory().countItem(Items.EMERALD) == 1, "an empty hand left " + table.item() + " and has " + player.getInventory().countItem(Items.EMERALD));
            use(player, at, Direction.UP, new ItemStack(Items.EMERALD));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the last emerald is on the table and in the hand");
            level.destroyBlock(at, true);
            helper.runAfterDelay(2, () -> {
                int emeralds = lying(level, at, Items.EMERALD), tables = lying(level, at, ModBlocks.TABLE.get().asItem());
                clear(level, at);
                helper.assertTrue(emeralds == 1 && tables == 1, "a broken table dropped " + emeralds + " emeralds and " + tables + " tables");
                helper.succeed();
            });
        });
    }

    /** Three tables in a row stand on the four legs at its ends, come apart when the middle one goes, and turn with a ship. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tablesSideBySideAreOneLongOne(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_636_100, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            try {
                clear(level, at);
                for (int x = -1; x <= 1; x++) {
                    level.setBlock(at.offset(x, -1, 0), Blocks.STONE.defaultBlockState(), 3);
                    use(player, at.offset(x, -1, 0), Direction.UP, new ItemStack(ModBlocks.TABLE.get()));
                }
                helper.assertTrue(legs(level, at.west()) == 2 && legs(level, at) == 0 && legs(level, at.east()) == 2,
                        "three in a row have " + legs(level, at.west()) + ", " + legs(level, at) + " and " + legs(level, at.east()) + " legs");
                level.removeBlock(at, false);
                helper.assertTrue(legs(level, at.west()) == 4 && legs(level, at.east()) == 4, "with the middle one gone " + legs(level, at.west()) + " and " + legs(level, at.east()));
                for (BlockState state : ModBlocks.TABLE.get().getStateDefinition().getPossibleStates()) {
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        boolean joined = state.getValue(TableBlock.JOINS.get(side));
                        helper.assertTrue(state.rotate(Rotation.CLOCKWISE_90).getValue(TableBlock.JOINS.get(side.getClockWise())) == joined, state + " turned loses its " + side);
                        helper.assertTrue(state.mirror(Mirror.LEFT_RIGHT).getValue(TableBlock.JOINS.get(Mirror.LEFT_RIGHT.mirror(side))) == joined, state + " mirrored loses its " + side);
                    }
                }
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }

    private static int legs(ServerLevel level, BlockPos table) {
        BlockState state = level.getBlockState(table);
        return (int) Direction.Plane.HORIZONTAL.stream().filter(side -> TableBlock.leg(state, side)).count();
    }

    /** Whatever is in hand, a stool is sat on and stays a stool: a dye makes one of Create's own seats of another colour. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aStoolIsSatOnWithAnythingInHand(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_637_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            Block stool = ModBlocks.STOOL.get();
            try {
                level.setBlock(at, stool.defaultBlockState(), 3);
                for (ItemStack held : new ItemStack[] {ItemStack.EMPTY, new ItemStack(Items.RED_DYE), new ItemStack(Items.STONE)}) {
                    use(player, at, Direction.UP, held);
                    helper.assertTrue(player.isPassenger() && SeatBlock.isSeatOccupied(level, at) && level.getBlockState(at).is(stool), "with " + held + " in hand: seated " + player.isPassenger() + " on " + level.getBlockState(at));
                    player.stopRiding();
                    level.getEntitiesOfClass(com.simibubi.create.content.contraptions.actors.seat.SeatEntity.class, new AABB(at)).forEach(net.minecraft.world.entity.Entity::discard);
                }
            } finally {
                clear(level, at);
            }
            helper.succeed();
        });
    }
}
