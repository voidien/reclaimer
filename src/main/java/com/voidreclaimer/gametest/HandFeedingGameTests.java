package com.voidreclaimer.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Feeding another mod's machine by hand ({@code machine/HandFeeding}): the blocks of {@code #void_reclaimer:fed_by_click} and {@code filled_by_click}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HandFeedingGameTests {
    private HandFeedingGameTests() {}

    /**
     * A click with an item puts the stack into a Basin. Sneaking, a bucket and the sponge stay the Basin's own: the bucket pours its
     * water in, the sponge takes it out again, and neither ends up in the Basin as an item (n1122a-drop-while-flying).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickPutsTheHeldStackIntoABasin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
            BasinBlockEntity basin = (BasinBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            player.setShiftKeyDown(true);
            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 5));
            player.setShiftKeyDown(false);
            helper.assertTrue(count(basin) == 0 && player.getMainHandItem().getCount() == 5, "a sneaking click fed the Basin " + count(basin));

            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 5));
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the hand kept " + player.getMainHandItem());
            helper.assertTrue(count(basin) == 5, "the Basin holds " + count(basin) + " items, not the 5 nuggets");

            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(count(basin) == 5, "the bucket went in as an item: the Basin holds " + count(basin));
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the emptied bucket");
            helper.assertTrue(water(level, pos) == 1000, "the Basin holds " + water(level, pos) + " mB of water, not the bucket's 1000");

            click(player, level, pos, new ItemStack(Items.SPONGE));
            helper.assertTrue(count(basin) == 5 && player.getMainHandItem().is(Items.SPONGE), "the sponge went into the Basin as an item");
            helper.assertTrue(water(level, pos) == 0, "the sponge left " + water(level, pos) + " mB in the Basin");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A click with an item on a Basin's filter slot sets Create's filter and the player is told (n1123c-filter-slot-hint): the real
     * click is noted before Create takes it, the next tick tells once, a click that changes nothing tells nothing, and a filter that is
     * cleared tells nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickThatSetsAFilterIsTold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            var filter = com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour.get(level, pos,
                    com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour.TYPE);
            helper.assertTrue(filter != null, "Create's Basin has no filter any more");
            var slot = filter.getSlotPositioning();
            if (slot instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform.Sided sided) {
                sided.fromSide(Direction.NORTH);
            }
            Vec3 at = Vec3.atLowerCornerOf(pos).add(slot.getLocalOffset(level, pos, level.getBlockState(pos)));
            ItemStack held = new ItemStack(Items.IRON_NUGGET, 5);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.NORTH, pos, false));
            helper.assertTrue(filter.getFilter(Direction.NORTH).is(Items.IRON_NUGGET) && player.getMainHandItem().getCount() == 5,
                    "a click on the Basin's filter slot at " + at + " left the filter " + filter.getFilter(Direction.NORTH) + " and the hand "
                            + player.getMainHandItem() + " (want the nugget as the filter and all 5 kept)");
            helper.assertTrue(com.voidreclaimer.machine.FilterHint.told(player), "the click that set the filter told nothing");
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "it told twice");

            player.gameMode.useItemOn(player, level, held, InteractionHand.MAIN_HAND, new BlockHitResult(at, Direction.NORTH, pos, false));
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "a click that left the filter as it was told of a filter set");

            helper.assertTrue(com.voidreclaimer.machine.FilterHint.watch(player, pos, Direction.NORTH), "the Basin's filter was not watched");
            filter.setFilter(ItemStack.EMPTY);
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.told(player), "a filter that was cleared told of a filter set");
            helper.assertTrue(!com.voidreclaimer.machine.FilterHint.watch(player, pos.above(3), Direction.NORTH), "empty space was watched for a filter");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A pack's own block joins by the tag: the test pack names the Dropper, and a Dispenser beside it, in no tag, is not fed. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackBlockInTheTagIsFedByClickToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_200, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.east(3), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.DROPPER.defaultBlockState(), 3);
            level.setBlock(pos.east(3), Blocks.DISPENSER.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            click(player, level, pos, new ItemStack(Items.IRON_NUGGET, 3));
            helper.assertTrue(held(level, pos) == 3 && player.getMainHandItem().isEmpty(), "the Dropper holds " + held(level, pos) + " of the 3 nuggets");
            click(player, level, pos.east(3), new ItemStack(Items.IRON_NUGGET, 3));
            helper.assertTrue(held(level, pos.east(3)) == 0, "a Dispenser, in no tag, was fed " + held(level, pos.east(3)));
            player.closeContainer();
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A bucket pours into a Spout and an empty one fills from it, from below too; a second bucket the tank has no room for stays
     * full and wets nothing beside the Spout (n1122b-spout-bucket).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBucketFillsASpoutByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_400, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, AllBlocks.SPOUT.getDefaultState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(water(level, pos) == 1000, "the Spout holds " + water(level, pos) + " mB, not the bucket's 1000");
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "the hand holds " + player.getMainHandItem() + ", not the emptied bucket");

            // The click has to end at the Spout: a click passed on makes the client use the bucket next, which empties it into the world.
            InteractionResult second = click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "a bucket the full Spout had no room for was emptied");
            helper.assertTrue(second == InteractionResult.FAIL, "a bucket the full Spout had no room for was passed on (" + second + "), to be emptied beside it");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            BlockHitResult below = new BlockHitResult(Vec3.atCenterOf(pos).add(0, -0.5, 0), Direction.DOWN, pos, false);
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, below);
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && water(level, pos) == 0,
                    "an empty bucket from below left " + water(level, pos) + " mB and holds " + player.getMainHandItem());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A pack's own block joins by the tag: the test pack names the Electrolyzer, whose water tank a bucket then fills. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackBlockInTheTagIsFilledByClickToo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(686_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, com.voidreclaimer.registry.ModBlocks.ELECTROLYZER.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            click(player, level, pos, new ItemStack(Items.WATER_BUCKET));
            helper.assertTrue(water(level, pos) == 1000 && player.getMainHandItem().is(Items.BUCKET),
                    "the Electrolyzer holds " + water(level, pos) + " mB and the hand " + player.getMainHandItem());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static int count(BasinBlockEntity basin) {
        int count = 0;
        for (int slot = 0; slot < basin.getInputInventory().getSlots(); slot++) {
            count += basin.getInputInventory().getStackInSlot(slot).getCount();
        }
        return count;
    }

    private static int held(ServerLevel level, BlockPos pos) {
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        int count = 0;
        for (int slot = 0; items != null && slot < items.getSlots(); slot++) {
            count += items.getStackInSlot(slot).getCount();
        }
        return count;
    }

    private static int water(ServerLevel level, BlockPos pos) {
        IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        int amount = 0;
        for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
            if (fluids.getFluidInTank(tank).is(Fluids.WATER)) {
                amount += fluids.getFluidInTank(tank).getAmount();
            }
        }
        return amount;
    }

    /** A click on the block's north face with {@code stack} in the main hand, through the server's own path for a player's click. */
    static InteractionResult click(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
        return player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
    }
}
