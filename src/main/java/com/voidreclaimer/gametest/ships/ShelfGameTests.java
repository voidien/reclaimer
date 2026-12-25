package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.ShelfBlock;
import com.voidreclaimer.hull.ShelfBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Wall Shelf and the Tool Hooks (the owner's pick of 2026-12-25): a hand puts one thing on each place and takes it back, and nothing else does. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShelfGameTests {
    private ShelfGameTests() {}

    /** A click with {@code stack} in hand on the front of the shelf at {@code at}, {@code right} and {@code up} from its middle for one who faces it, in blocks. */
    private static void click(ServerPlayer player, BlockPos at, double right, double up, ItemStack stack) {
        Direction facing = player.serverLevel().getBlockState(at).getValue(ShelfBlock.FACING);
        Vec3 where = Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal()).scale(right)).add(0, up, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(where, facing, at, false));
    }

    private static int lying(ServerLevel level, BlockPos near, net.minecraft.world.item.Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(4)).stream().filter(drop -> drop.getItem().is(item)).mapToInt(drop -> drop.getItem().getCount()).sum();
    }

    /** On each of the four walls: every place takes the stack used on it, from the top left on, and more of the same until it is full; it takes no other thing, and an empty hand has back all it points at. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShelfShowsAStackAPlaceAndGivesItBack(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_737_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            for (ShelfBlock block : List.of(ModBlocks.WALL_SHELF.get(), ModBlocks.TOOL_HOOKS.get())) {
                ShelfBlock.Layout layout = block.layout();
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(at, block.defaultBlockState().setValue(ShelfBlock.FACING, facing), 3);
                    ShelfBlockEntity shelf = (ShelfBlockEntity) level.getBlockEntity(at);
                    helper.assertTrue(shelf.places() == layout.places() && level.getCapability(Capabilities.ItemHandler.BLOCK, at, null) == null, "it has " + shelf.places() + " places, or a hopper reaches it");
                    var things = List.of(Items.EMERALD, Items.DIAMOND, Items.CLOCK, Items.COMPASS, Items.STONE, Items.IRON_PICKAXE);
                    int place = 0;
                    for (int row = 0; row < layout.rows(); row++) {
                        for (int column = 0; column < layout.columns(); column++, place++) {
                            ItemStack stack = new ItemStack(things.get(place), Math.min(3, things.get(place).getDefaultMaxStackSize()));
                            int had = stack.getCount();
                            click(player, at, (column + 0.5) / layout.columns() - 0.5, 0.5 - (row + 0.5) / layout.rows(), stack);
                            helper.assertTrue(shelf.item(place).is(things.get(place)) && shelf.item(place).getCount() == had && player.getMainHandItem().isEmpty(),
                                    block + " facing " + facing + " has " + shelf.item(place) + " on place " + place + " and the hand " + player.getMainHandItem());
                        }
                    }
                    click(player, at, -0.4, 0.4, new ItemStack(Items.DIRT, 2));
                    helper.assertTrue(shelf.item(0).is(Items.EMERALD) && player.getMainHandItem().getCount() == 2 && level.getBlockState(at.relative(facing)).isAir(), "a taken place took dirt, or it went before it");
                    click(player, at, -0.4, 0.4, new ItemStack(Items.EMERALD, 64));
                    helper.assertTrue(shelf.item(0).getCount() == 64 && player.getMainHandItem().getCount() == 3, "of 64 more emeralds on 3 the place has " + shelf.item(0) + " and the hand " + player.getMainHandItem());

                    ShelfBlockEntity again = new ShelfBlockEntity(at, level.getBlockState(at));
                    again.loadCustomOnly(shelf.saveCustomOnly(level.registryAccess()), level.registryAccess());
                    helper.assertTrue(again.item(layout.places() - 1).is(things.get(layout.places() - 1)) && again.item(0).getCount() == 64, "saved and loaded, its last place has " + again.item(layout.places() - 1));

                    player.getInventory().clearContent();
                    click(player, at, -0.4, 0.4, ItemStack.EMPTY);
                    helper.assertTrue(shelf.item(0).isEmpty() && !shelf.item(1).isEmpty() && player.getInventory().countItem(Items.EMERALD) == 64,
                            "an empty hand left " + shelf.item(0) + " and has " + player.getInventory().countItem(Items.EMERALD) + " emeralds");
                    shelf.clearContent();
                }
            }
            ShelfBlockEntity shelf = (ShelfBlockEntity) level.getBlockEntity(at);
            shelf.slots().setStackInSlot(0, new ItemStack(Items.EMERALD, 20));
            shelf.slots().setStackInSlot(3, new ItemStack(Items.DIAMOND));
            level.destroyBlock(at, true);
            helper.runAfterDelay(2, () -> {
                String dropped = lying(level, at, Items.EMERALD) + " emeralds, " + lying(level, at, Items.DIAMOND) + " diamonds, " + lying(level, at, ModBlocks.TOOL_HOOKS.get().asItem()) + " hooks";
                level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).forEach(ItemEntity::discard);
                helper.assertTrue(dropped.equals("20 emeralds, 1 diamonds, 1 hooks"), "broken it dropped " + dropped);
                helper.succeed();
            });
        });
    }

    /** It goes on the wall that is clicked, and on a floor it faces the player. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aShelfGoesOnTheWallThatIsClicked(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_737_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 2, at.getZ() + 2.5);
            player.setYRot(Direction.NORTH.toYRot());
            for (Direction face : Direction.values()) {
                BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.WALL_SHELF.get()));
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(at).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)), face, at, false));
                BlockState put = level.getBlockState(at.relative(face));
                Direction want = face.getAxis().isHorizontal() ? face : Direction.SOUTH;
                helper.assertTrue(put.is(ModBlocks.WALL_SHELF.get()) && put.getValue(ShelfBlock.FACING) == want, "on the " + face + " side: " + put);
                AABB box = put.getShape(level, at.relative(face)).bounds();
                double wall = want.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.min(want.getAxis()) : 1 - box.max(want.getAxis());
                helper.assertTrue(Math.abs(wall) < 1.0e-6 && Math.abs(box.max(want.getAxis()) - box.min(want.getAxis()) - 0.5) < 1.0e-6, "its box is " + box);
            }
            BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
            helper.succeed();
        });
    }
}
